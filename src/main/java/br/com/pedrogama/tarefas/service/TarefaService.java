package br.com.pedrogama.tarefas.service;

import br.com.pedrogama.tarefas.model.Responsavel;
import br.com.pedrogama.tarefas.model.Situacao;
import br.com.pedrogama.tarefas.model.Tarefa;
import br.com.pedrogama.tarefas.repository.FiltroTarefa;
import br.com.pedrogama.tarefas.repository.ResponsavelRepository;
import br.com.pedrogama.tarefas.repository.TarefaRepository;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

@ApplicationScoped
public class TarefaService {

    // O servidor pode estar em outro fuso, e isso mudaria o dia perto da meia-noite.
    private static final ZoneId FUSO = ZoneId.of("America/Fortaleza");

    private TarefaRepository tarefaRepository;
    private ResponsavelRepository responsavelRepository;

    // Exigido pelo CDI para criar o proxy do bean.
    protected TarefaService() {
    }

    @Inject
    public TarefaService(TarefaRepository tarefaRepository, ResponsavelRepository responsavelRepository) {
        this.tarefaRepository = tarefaRepository;
        this.responsavelRepository = responsavelRepository;
    }

    public List<Tarefa> listar(FiltroTarefa filtro) {
        return tarefaRepository.listar(filtro);
    }

    public List<Responsavel> listarResponsaveis() {
        return responsavelRepository.listar();
    }

    public Tarefa buscar(Long id) {
        return tarefaRepository.buscarPorId(id)
                .orElseThrow(() -> new RegraNegocioException("Tarefa não encontrada."));
    }

    public Tarefa criar(Tarefa tarefa, Long responsavelId) {
        validarDeadline(tarefa.getDeadline());
        tarefa.setResponsavel(buscarResponsavel(responsavelId));
        tarefa.setSituacao(Situacao.EM_ANDAMENTO);
        return tarefaRepository.salvar(tarefa);
    }

    public Tarefa atualizar(Tarefa tarefa, Long responsavelId) {
        Tarefa atual = buscar(tarefa.getId());
        // Uma tarefa atrasada ainda pode ser editada, desde que o deadline continue o mesmo.
        if (!tarefa.getDeadline().equals(atual.getDeadline())) {
            validarDeadline(tarefa.getDeadline());
        }
        tarefa.setResponsavel(buscarResponsavel(responsavelId));
        // A tarefa pode ter sido concluída ou bloqueada enquanto a tela de edição estava aberta.
        tarefa.setSituacao(atual.getSituacao());
        tarefa.setMotivoBloqueio(atual.getMotivoBloqueio());
        return tarefaRepository.salvar(tarefa);
    }

    public void concluir(Long id) {
        Tarefa tarefa = buscar(id);
        if (tarefa.getSituacao() == Situacao.CONCLUIDA) {
            throw new RegraNegocioException("Esta tarefa já está concluída.");
        }
        if (tarefa.isBloqueada()) {
            throw new RegraNegocioException("Esta tarefa está bloqueada. Desbloqueie antes de concluir.");
        }
        tarefa.setSituacao(Situacao.CONCLUIDA);
        tarefaRepository.salvar(tarefa);
    }

    public void bloquear(Long id, String motivo) {
        Tarefa tarefa = buscar(id);
        if (tarefa.getSituacao() == Situacao.CONCLUIDA) {
            throw new RegraNegocioException("Uma tarefa concluída não pode ser bloqueada.");
        }
        if (tarefa.isBloqueada()) {
            throw new RegraNegocioException("Esta tarefa já está bloqueada.");
        }
        if (motivo == null || motivo.isBlank()) {
            throw new RegraNegocioException("Informe o motivo do bloqueio.");
        }
        if (motivo.trim().length() > 500) {
            throw new RegraNegocioException("O motivo deve ter no máximo 500 caracteres.");
        }
        tarefa.setMotivoBloqueio(motivo.trim());
        tarefaRepository.salvar(tarefa);
    }

    public void desbloquear(Long id) {
        Tarefa tarefa = buscar(id);
        if (!tarefa.isBloqueada()) {
            throw new RegraNegocioException("Esta tarefa não está bloqueada.");
        }
        tarefa.setMotivoBloqueio(null);
        tarefaRepository.salvar(tarefa);
    }

    public void excluir(Long id) {
        buscar(id);
        tarefaRepository.excluir(id);
    }

    public boolean estaAtrasada(Tarefa tarefa) {
        return tarefa.getSituacao() == Situacao.EM_ANDAMENTO && jaPassou(tarefa.getDeadline());
    }

    private Responsavel buscarResponsavel(Long id) {
        return responsavelRepository.buscarPorId(id)
                .orElseThrow(() -> new RegraNegocioException("Responsável não encontrado."));
    }

    private void validarDeadline(LocalDate deadline) {
        if (jaPassou(deadline)) {
            throw new RegraNegocioException("O deadline não pode ser anterior à data de hoje.");
        }
    }

    private boolean jaPassou(LocalDate data) {
        return data.isBefore(LocalDate.now(FUSO));
    }
}
