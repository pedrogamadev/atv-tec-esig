package br.com.pedrogama.tarefas.repository;

import br.com.pedrogama.tarefas.config.JpaConfig;
import br.com.pedrogama.tarefas.model.Situacao;
import br.com.pedrogama.tarefas.model.Tarefa;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.TypedQuery;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@ApplicationScoped
public class TarefaRepository {

    @Inject
    private JpaConfig jpaConfig;

    public List<Tarefa> listar(FiltroTarefa filtro) {
        // O "join fetch" traz o responsável na mesma consulta, sem uma busca extra por linha.
        // Na dependência é "left join", porque nem toda tarefa depende de outra.
        StringBuilder jpql = new StringBuilder("select t from Tarefa t join fetch t.responsavel")
                .append(" left join fetch t.dependeDe where 1 = 1");
        Map<String, Object> parametros = new HashMap<>();

        if (filtro.getNumero() != null) {
            jpql.append(" and t.id = :numero");
            parametros.put("numero", filtro.getNumero());
        }
        if (filtro.getTexto() != null && !filtro.getTexto().isBlank()) {
            // locate em vez de like: assim "%" e "_" digitados são tratados como texto comum.
            jpql.append(" and (locate(lower(:texto), lower(t.titulo)) > 0")
                    .append(" or locate(lower(:texto), lower(t.descricao)) > 0)");
            parametros.put("texto", filtro.getTexto().trim());
        }
        if (filtro.getResponsavelId() != null) {
            jpql.append(" and t.responsavel.id = :responsavelId");
            parametros.put("responsavelId", filtro.getResponsavelId());
        }
        if (filtro.getSituacao() != null) {
            jpql.append(" and t.situacao = :situacao");
            parametros.put("situacao", filtro.getSituacao());
        }
        jpql.append(" order by t.deadline, t.id");

        return jpaConfig.executarEmTransacao(em -> {
            TypedQuery<Tarefa> consulta = em.createQuery(jpql.toString(), Tarefa.class);
            parametros.forEach(consulta::setParameter);
            return consulta.getResultList();
        });
    }

    public Optional<Tarefa> buscarPorId(Long id) {
        return jpaConfig.executarEmTransacao(em -> em
                .createQuery("select t from Tarefa t join fetch t.responsavel left join fetch t.dependeDe"
                        + " where t.id = :id", Tarefa.class)
                .setParameter("id", id)
                .getResultStream()
                .findFirst());
    }

    public boolean temTarefaEsperando(Long id) {
        return jpaConfig.executarEmTransacao(em -> em
                .createQuery("select count(t) from Tarefa t where t.dependeDe.id = :id and t.situacao = :situacao",
                        Long.class)
                .setParameter("id", id)
                .setParameter("situacao", Situacao.EM_ANDAMENTO)
                .getSingleResult()) > 0;
    }

    // O merge insere quando a tarefa não tem id e atualiza quando tem.
    public Tarefa salvar(Tarefa tarefa) {
        return jpaConfig.executarEmTransacao(em -> em.merge(tarefa));
    }

    public void excluir(Long id) {
        jpaConfig.executarEmTransacao(em -> em
                .createQuery("delete from Tarefa t where t.id = :id")
                .setParameter("id", id)
                .executeUpdate());
    }
}
