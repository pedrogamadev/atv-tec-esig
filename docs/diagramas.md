# Diagramas técnicos

Como o Gerenciador de Tarefas funciona por dentro, da visão geral até as regras de negócio. Para rodar o projeto, veja o [README](../README.md).

1. [Visão geral do sistema](#1-visão-geral-do-sistema)
2. [Camadas do código](#2-camadas-do-código)
3. [Modelo de dados](#3-modelo-de-dados)
4. [O que acontece quando a aplicação sobe](#4-o-que-acontece-quando-a-aplicação-sobe)
5. [Caminho de uma ação: concluir uma tarefa](#5-caminho-de-uma-ação-concluir-uma-tarefa)
6. [Ciclo de vida da tarefa](#6-ciclo-de-vida-da-tarefa)
7. [Dependência sem espera circular](#7-dependência-sem-espera-circular)
8. [Do código ao contêiner](#8-do-código-ao-contêiner)
9. [Limites atuais e evolução](#9-limites-atuais-e-evolução)

## 1. Visão geral do sistema

Uma única aplicação web e um banco. O servidor monta o HTML, então não existe um front-end separado nem uma API REST.

```mermaid
flowchart LR
    U["Navegador"]

    subgraph R["Render"]
        subgraph C["Contêiner Docker"]
            subgraph T["Tomcat 10.1"]
                APP["Aplicação (ROOT.war)<br/>JSF + CDI + JPA"]
                S[("Sessão HTTP<br/>estado das telas")]
                H["HikariCP<br/>até 5 conexões"]
            end
        end
        DB[("PostgreSQL")]
    end

    U -->|"HTTPS: páginas e AJAX"| APP
    APP --- S
    APP --> H
    H -->|"JDBC"| DB
```

**Por que assim:** para um sistema deste tamanho, uma aplicação só é mais simples de desenvolver, testar e publicar. O endereço e a senha do banco vêm de variáveis de ambiente, e por isso o mesmo contêiner roda no computador e na nuvem.

## 2. Camadas do código

Cada camada só chama a seguinte.

```mermaid
flowchart LR
    I["index.xhtml"] --> LB["TarefaListaBean"]
    CAD["cadastro.xhtml"] --> CB["TarefaCadastroBean"]
    LB --> TS["TarefaService"]
    CB --> TS
    TS --> TR["TarefaRepository"]
    TS --> RR["ResponsavelRepository"]
    TR --> JC["JpaConfig"]
    RR --> JC
    JC -->|"Hibernate"| DB[("PostgreSQL")]
```

| Camada | Papel |
|---|---|
| Telas (`.xhtml`) | O que a pessoa vê |
| Beans (`web`) | Estado da tela e cliques |
| Service | Regras de negócio |
| Repositories | Consultas ao banco |
| `JpaConfig` | Conexão e transações |

- **Regras só no Service.** As duas telas passam pelas mesmas validações, e os testes trocam os repositórios por mocks, sem precisar de banco.
- **`@ViewScoped` nos Beans.** O estado dura enquanto a pessoa está na mesma tela. Os filtros continuam lá entre um clique e outro, e duas abas não se misturam.
- **`@ApplicationScoped` no Service e nos Repositories.** Eles não guardam dados de ninguém, então uma instância atende todos.

## 3. Modelo de dados

```mermaid
erDiagram
    RESPONSAVEL ||--o{ TAREFA : "é responsável por"
    TAREFA |o--o{ TAREFA : "é esperada por"

    RESPONSAVEL {
        bigint id PK
        varchar nome "até 100, obrigatório"
    }

    TAREFA {
        bigint id PK
        varchar titulo "até 150, obrigatório"
        varchar descricao "até 2000"
        bigint responsavel_id FK "obrigatório"
        varchar prioridade "ALTA, MEDIA ou BAIXA"
        date deadline "obrigatório"
        varchar situacao "EM_ANDAMENTO ou CONCLUIDA"
        varchar motivo_bloqueio "até 500"
        bigint depende_de_id FK "outra tarefa, opcional"
    }
```

- **"Bloqueada" e "Atrasada" não são colunas.** São calculadas a partir dos outros dados, então nunca ficam desatualizadas.
- **O banco também protege os dados**, com chaves estrangeiras, `NOT NULL` e `CHECK` na prioridade e na situação.
- **Índice em `(situacao, deadline)`**, porque a lista abre filtrando por situação e ordenando por prazo.

## 4. O que acontece quando a aplicação sobe

```mermaid
sequenceDiagram
    participant T as Tomcat
    participant J as JpaConfig
    participant F as Flyway
    participant H as Hibernate
    participant DB as PostgreSQL

    T->>J: evento Startup do CDI
    J->>J: lê DB_URL, DB_USER e DB_PASSWORD
    J->>F: migrate()
    F->>DB: quais scripts já rodaram?
    F->>DB: executa só os que faltam (V1, V2, V3)
    J->>H: cria o EntityManagerFactory
    H->>DB: confere se as tabelas batem com as classes
    Note over T,DB: Banco fora do ar ou tabela diferente: o erro aparece aqui, não na primeira tela
```

**Por que Flyway e não o Hibernate criando as tabelas:** cada mudança do banco fica em um script versionado no Git e roda na mesma ordem em qualquer ambiente. O Hibernate só valida (`hbm2ddl.auto=validate`).

## 5. Caminho de uma ação: concluir uma tarefa

```mermaid
sequenceDiagram
    actor P as Pessoa
    participant V as index.xhtml
    participant B as TarefaListaBean
    participant S as TarefaService
    participant R as TarefaRepository
    participant DB as PostgreSQL

    P->>V: clica em "Concluir"
    V->>B: AJAX: concluir(id)
    B->>S: concluir(id)
    S->>R: buscarPorId(id)
    R->>DB: SELECT (transação 1)
    DB-->>S: tarefa com responsável e dependência

    alt já concluída, esperando outra ou bloqueada
        S-->>B: RegraNegocioException
        B->>B: prepara a mensagem de erro
    else pode concluir
        S->>S: situação = CONCLUIDA
        S->>R: salvar(tarefa)
        R->>DB: UPDATE (transação 2)
        S-->>B: concluída
        B->>B: prepara a mensagem de sucesso
    end

    B->>S: listar(filtro)
    S->>R: listar(filtro)
    R->>DB: SELECT (nova transação)
    DB-->>B: lista atualizada
    B-->>V: atualiza só a tabela e as mensagens
    V-->>P: mostra o resultado
```

- **A tarefa é buscada de novo antes de concluir**, porque outra pessoa pode ter mudado algo desde que a lista foi aberta.
- **Cada chamada ao Repository é uma transação.** O Tomcat não gerencia transações, então abrir, confirmar, desfazer e fechar ficam em um só método: `JpaConfig.executarEmTransacao`.
- **Uma consulta por lista.** O `join fetch` traz a tarefa, o responsável e a dependência juntos, o que evita uma busca extra por linha (o problema N+1).

## 6. Ciclo de vida da tarefa

O banco guarda duas situações. "Bloqueada" é uma condição dentro de "Em andamento".

```mermaid
stateDiagram-v2
    state "Em andamento" as EmAndamento {
        Livre --> Bloqueada: ganha motivo ou dependência
        Bloqueada --> Livre: não resta motivo nem espera
    }
    state "Concluída" as Concluida

    [*] --> Livre: criar
    [*] --> Bloqueada: criar dependendo de outra
    Livre --> Concluida: concluir
```

Uma tarefa está bloqueada quando:

```
tem motivo escrito   OU   depende de uma tarefa que ainda não foi concluída
```

- **A liberação é automática.** Quando a tarefa esperada é concluída, a segunda parte da regra passa a ser falsa. Nenhum código precisa procurar e atualizar as dependentes.
- **Se também houver um motivo escrito**, ela continua bloqueada até alguém clicar em "Desbloquear".
- **Excluir** vale para qualquer tarefa, menos uma em andamento que outra em andamento esteja esperando.

## 7. Dependência sem espera circular

Se A espera B e B espera A, nenhuma das duas termina. Antes de salvar uma dependência, o Service segue a fila de espera.

```mermaid
flowchart LR
    A["Tarefa X quer depender de Y"] --> B{"Y existe?"}
    B -->|"não"| E1["Erro: não existe mais"]
    B -->|"sim"| C["Olha para Y"]
    C --> D{"É a própria X?"}
    D -->|"sim"| E2["Erro: Y já está esperando X"]
    D -->|"não"| F{"Ela espera outra<br/>em andamento?"}
    F -->|"sim"| G["Olha para a próxima da fila"]
    G --> D
    F -->|"não"| OK["Dependência aceita"]
```

Exemplo: a tarefa 1 espera a 2, e a 2 espera a 3. Se alguém tentar fazer a 3 esperar a 1, a fila seria `1 → 2 → 3`. Ela volta para a própria 3, e o sistema recusa.

Como cada tarefa depende de no máximo uma outra, a fila é uma linha reta. Basta um laço simples, com uma consulta por passo.

## 8. Do código ao contêiner

O `Dockerfile` tem duas etapas: uma compila e a outra só executa.

```mermaid
flowchart LR
    G["Código-fonte"] --> M

    subgraph E1["Etapa 1: Maven + JDK 17"]
        M["mvn clean package"] --> TE{"Testes<br/>passaram?"}
        TE -->|"sim"| W["gerenciador-tarefas.war"]
    end

    TE -->|"não"| X["Build interrompido"]

    subgraph E2["Etapa 2: Tomcat + JRE 17"]
        RT["ROOT.war"]
    end

    W --> RT
    RT --> L["Docker Compose<br/>no computador"]
    RT --> N["Render<br/>na nuvem"]
```

- **Imagem final menor:** Maven, JDK e código-fonte ficam na primeira etapa.
- **Teste quebrado não vira imagem**, porque os testes rodam durante o build.
- **No Docker Compose**, a aplicação só sobe depois que o banco responde ao `healthcheck`.

## 9. Limites atuais e evolução

As escolhas atuais servem bem a uma equipe pequena. Isto é o que mudaria se o uso crescesse. Nada desta seção está implementado.

| Hoje | Quando vira problema | Próximo passo |
|---|---|---|
| Sem login | Mais de uma equipe usando | Autenticação e permissões |
| Duas edições ao mesmo tempo: a última vence | Várias pessoas na mesma tarefa | Coluna de versão com `@Version` (bloqueio otimista) |
| Validar e salvar são transações separadas | Ações simultâneas em tarefas ligadas | Uma transação por operação do Service |
| A lista carrega todos os resultados e pagina na memória | Milhares de tarefas | Paginação no banco, com `LazyDataModel` |
| A busca por texto percorre as tarefas filtradas | Muitas tarefas com descrição longa | Índice de texto no PostgreSQL |
| Uma instância, com a sessão na memória | Muitos acessos ao mesmo tempo | Várias instâncias com balanceador |

Um desenho possível para mais acessos:

```mermaid
flowchart LR
    U["Navegadores"] --> LB["Balanceador<br/>com sessão fixa"]
    LB --> A1["Aplicação 1"]
    LB --> A2["Aplicação 2"]
    A1 --> DB[("PostgreSQL")]
    A2 --> DB
```

A **sessão fixa** é necessária porque o JSF guarda o estado das telas na memória do servidor: cada pessoa precisa voltar sempre para a mesma instância. O total de conexões também cresce, com até 5 por instância.
