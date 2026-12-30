package br.com.pedrogama.tarefas.repository;

import br.com.pedrogama.tarefas.config.JpaConfig;
import br.com.pedrogama.tarefas.model.Responsavel;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import java.util.List;
import java.util.Optional;

@ApplicationScoped
public class ResponsavelRepository {

    @Inject
    private JpaConfig jpaConfig;

    public List<Responsavel> listar() {
        return jpaConfig.executarEmTransacao(em -> em
                .createQuery("select r from Responsavel r order by r.nome", Responsavel.class)
                .getResultList());
    }

    public Optional<Responsavel> buscarPorId(Long id) {
        return jpaConfig.executarEmTransacao(em -> Optional.ofNullable(em.find(Responsavel.class, id)));
    }
}
