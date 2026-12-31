# Gerenciador de Tarefas

Um sistema simples para organizar tarefas: você cadastra, edita, conclui, exclui e encontra o que precisa usando filtros. Cada tarefa tem um responsável, uma prioridade e um prazo.

Projeto feito para a atividade técnica de Estágio Pessoa Desenvolvedora Java da ESIG Group.

**Link da aplicação publicada:** https://gerenciador-tarefas-pjh8.onrender.com

## O que foi feito

| Item | Situação | Como |
|---|---|---|
| a) Aplicação Java Web com JSF | Feito | Telas em Jakarta Faces 4.0 com PrimeFaces |
| b) Dados no PostgreSQL | Feito | As tabelas são criadas sozinhas na primeira execução |
| c) JPA | Feito | Hibernate 6 |
| d) Testes de unidade | Feito | 27 testes das regras de negócio, com JUnit 5 e Mockito |
| e) Publicação em nuvem | Feito | Publicado no Render, com Docker e PostgreSQL |
| f) Outros diferenciais | Feito | Veja a lista abaixo |

Diferenciais incluídos:

- tarefa atrasada aparece destacada na lista, com o texto "Atrasada" além da cor;
- etiqueta colorida para a prioridade;
- janela com os detalhes da tarefa, aberta ao clicar no título;
- dependência entre tarefas: uma só pode ser concluída depois da outra;
- bloqueio de tarefa por um motivo escrito;
- telas que se adaptam ao celular;
- página de erro amigável, inclusive quando a sessão expira;
- Docker Compose, para subir a aplicação e o banco com um comando.

## Como funciona

- Toda tarefa nova começa **Em andamento**. Ao concluir, ela sai da lista de andamento.
- A lista abre mostrando as tarefas em andamento, das que vencem antes para as que vencem depois.
- Não dá para criar uma tarefa com prazo que já passou. Uma tarefa atrasada ainda pode ser editada, desde que o prazo continue o mesmo ou mude para uma data válida.
- Clicar no título mostra todos os dados da tarefa, inclusive a descrição.
- Uma tarefa pode **depender de outra**. A escolha é feita no cadastro, na edição ou no botão "Bloquear". Enquanto a outra não termina, a tarefa fica bloqueada. Quando a outra é concluída, ela se libera sozinha.
- Também dá para bloquear uma tarefa em andamento por um motivo escrito, por exemplo quando falta a resposta de um cliente.
- Uma tarefa bloqueada pode ser editada e excluída, mas não concluída. "Desbloquear" apaga o motivo e a dependência.
- Duas tarefas não podem ficar esperando uma pela outra, e não dá para excluir uma tarefa em andamento que outra está esperando.
- O bloqueio não muda a situação: a tarefa continua "Em andamento" e ainda pode aparecer como atrasada.
- O número da tarefa é gerado pelo banco.
- Os responsáveis ficam em uma tabela própria, que já vem com quatro nomes fictícios. O enunciado não pedia uma tela para cadastrá-los.

## Como rodar

Baixe o projeto primeiro:

```
git clone https://github.com/pedrogamadev/atv-tec-esig.git
cd atv-tec-esig
```

### Com Docker (mais fácil)

Você só precisa do Docker instalado e aberto.

```
docker compose up --build
```

Quando aparecer `Server startup` no terminal, abra http://localhost:8080.

Se a porta 8080 já estiver ocupada, copie o arquivo `.env.example` com o nome `.env`, troque o valor de `APP_PORT` (por exemplo, `8081`) e rode o comando de novo.

Para parar, use `Ctrl+C`. As tarefas continuam salvas para a próxima vez. Para apagar tudo, inclusive os dados, use `docker compose down -v`.

### Sem Docker

Você precisa de:

- JDK 17 ou 21, com a variável `JAVA_HOME` configurada;
- PostgreSQL 16 ou mais novo, rodando na porta 5432.

O Maven e o Tomcat são baixados automaticamente.

**1. Crie o usuário e o banco** (só na primeira vez). O comando pede a senha do usuário `postgres`:

```
psql -U postgres -c "CREATE USER tarefas PASSWORD 'tarefas'" -c "CREATE DATABASE tarefas OWNER tarefas"
```

No Windows, se o `psql` não for reconhecido, use o caminho completo, como `& "C:\Program Files\PostgreSQL\16\bin\psql.exe"` no PowerShell.

**2. Rode a aplicação.**

No Windows (PowerShell):

```
.\mvnw.cmd package cargo:run
```

No Linux ou no Mac:

```
./mvnw package cargo:run
```

Quando aparecer `Tomcat 10.1.63 started on port [8080]`, abra http://localhost:8080. Para usar outra porta, acrescente `"-Dporta=8081"` ao comando. Para parar, use `Ctrl+C`.

## Variáveis de ambiente

Nenhuma é obrigatória para rodar no seu computador. Os valores padrão servem só para o ambiente local.

| Variável | Para que serve | Valor padrão |
|---|---|---|
| `DB_URL` | Endereço do banco | `jdbc:postgresql://localhost:5432/tarefas` |
| `DB_USER` | Usuário do banco | `tarefas` |
| `DB_PASSWORD` | Senha do banco | `tarefas` |
| `APP_PORT` | Porta da aplicação no seu computador (só com Docker Compose) | `8080` |

Com Docker Compose, a `DB_URL` já é definida no `docker-compose.yml` e as outras podem ficar no arquivo `.env`. Sem Docker, defina as variáveis no terminal antes de rodar.

## Testes

Os testes conferem as regras de negócio e não precisam de banco nem de servidor:

```
.\mvnw.cmd clean verify
```

No Linux ou no Mac, use `./mvnw clean verify`. Se a aplicação estiver rodando sem Docker, pare-a antes, porque as duas coisas usam a pasta `target`.

## Organização do código

Toda ação segue o mesmo caminho:

```
tela (.xhtml) -> Bean -> Service -> Repository -> JPA/Hibernate -> PostgreSQL
```

| Pasta | O que tem |
|---|---|
| `src/main/webapp` | As telas e o CSS |
| `.../tarefas/web` | Beans: guardam o que está na tela e respondem aos cliques |
| `.../tarefas/service` | As regras de negócio |
| `.../tarefas/repository` | As consultas ao banco |
| `.../tarefas/model` | As classes que representam as tabelas |
| `.../tarefas/config` | A conexão com o banco e o controle das transações |
| `src/main/resources/db/migration` | Os scripts SQL que criam as tabelas |
| `src/test` | Os testes de unidade |

Os [diagramas técnicos](docs/diagramas.md) mostram a arquitetura, o banco e as principais regras.

## Tecnologias

- Java 17, Maven e Apache Tomcat 10.1
- Jakarta Faces 4.0 (Mojarra) e PrimeFaces 15
- CDI com Weld 5
- JPA com Hibernate 6 e HikariCP
- PostgreSQL 16 e Flyway
- Bean Validation com Hibernate Validator
- JUnit 5 e Mockito
- Docker
