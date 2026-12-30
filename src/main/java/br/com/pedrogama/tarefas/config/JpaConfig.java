package br.com.pedrogama.tarefas.config;

import jakarta.annotation.PreDestroy;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import jakarta.enterprise.event.Startup;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.Persistence;
import java.util.Map;
import java.util.function.Function;
import org.flywaydb.core.Flyway;

@ApplicationScoped
public class JpaConfig {

    private EntityManagerFactory entityManagerFactory;

    // O CDI só cria um bean no primeiro uso. Observar o Startup antecipa a conexão,
    // e um erro de banco aparece ao subir a aplicação, não na primeira tela aberta.
    void aoIniciar(@Observes Startup evento) {
        String url = variavel("DB_URL", "jdbc:postgresql://localhost:5432/tarefas");
        String usuario = variavel("DB_USER", "tarefas");
        String senha = variavel("DB_PASSWORD", "tarefas");

        // As migrations vêm antes porque o Hibernate apenas valida o schema, não cria tabelas.
        Flyway.configure()
                .dataSource(url, usuario, senha)
                .load()
                .migrate();

        entityManagerFactory = Persistence.createEntityManagerFactory("tarefasPU", Map.of(
                "jakarta.persistence.jdbc.url", url,
                "jakarta.persistence.jdbc.user", usuario,
                "jakarta.persistence.jdbc.password", senha));
    }

    // O Tomcat não gerencia transações, então abrir, confirmar, desfazer e fechar fica só aqui.
    public <T> T executarEmTransacao(Function<EntityManager, T> operacao) {
        EntityManager em = entityManagerFactory.createEntityManager();
        try {
            em.getTransaction().begin();
            T resultado = operacao.apply(em);
            em.getTransaction().commit();
            return resultado;
        } catch (RuntimeException e) {
            if (em.getTransaction().isActive()) {
                em.getTransaction().rollback();
            }
            throw e;
        } finally {
            em.close();
        }
    }

    @PreDestroy
    void encerrar() {
        if (entityManagerFactory != null) {
            entityManagerFactory.close();
        }
    }

    private static String variavel(String nome, String valorLocal) {
        String valor = System.getenv(nome);
        return valor == null || valor.isBlank() ? valorLocal : valor;
    }
}
