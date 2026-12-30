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
import java.util.ArrayList;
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

    // As opções do campo "Depende de": tudo que está em andamento, menos a própria tarefa.
    public List<Tarefa> listarOutrasEmAndamento(Long id) {
        List<Tarefa> tarefas = new ArrayList<>(tarefaRepository.listar(new FiltroTarefa()));
        tarefas.removeIf(tarefa -> tarefa.getId().equals(id));
        return tarefas;
    }

    public Tarefa buscar(Long id) {
        return tarefaRepository.buscarPorId(id)
                .orElseThrow(() -> new RegraNegocioException("Tarefa não encontrada."));
    }

    public Tarefa criar(Tarefa tarefa, Long responsavelId, Long dependeDeId) {
        validarDeadline(tarefa.getDeadline());
        tarefa.setResponsavel(buscarResponsavel(responsavelId));
        tarefa.setDependeDe(buscarDependencia(null, dependeDeId));
        tarefa.setSituacao(Situacao.EM_ANDAMENTO);
        return tarefaRepository.salvar(tarefa);
    }

    public Tarefa atualizar(Tarefa tarefa, Long responsavelId, Long dependeDeId) {
        Tarefa atual = buscar(tarefa.getId());
        // Uma tarefa atrasada ainda pode ser editada, desde que o deadline continue o mesmo.
        if (!tarefa.getDeadline().equals(atual.getDeadline())) {
            validarDeadline(tarefa.getDeadline());
        }
        tarefa.setResponsavel(buscarResponsavel(responsavelId));
        tarefa.setDependeDe(buscarDependencia(tarefa.getId(), dependeDeId));
        // A tarefa pode ter sido concluída ou bloqueada enquanto a tela de edição estava aberta.
        tarefa.setSituacao(atual.getSituacao());
        tarefa.setMotivoBloqueio(atual.getMotivoBloqueio());
        if (tarefa.getSituacao() == Situacao.CONCLUIDA && tarefa.isEsperandoOutra()) {
            throw new RegraNegocioException("Uma tarefa concluída não pode depender de outra em andamento.");
        }
        return tarefaRepository.salvar(tarefa);
    }

    public void concluir(Long id) {
        Tarefa tarefa = buscar(id);
        if (tarefa.getSituacao() == Situacao.CONCLUIDA) {
            throw new RegraNegocioException("Esta tarefa já está concluída.");
        }
        if (tarefa.isEsperandoOutra()) {
            throw new RegraNegocioException("Esta tarefa depende da tarefa " + tarefa.getDependeDe().getId()
                    + ", que ainda não foi concluída.");
        }
        if (tarefa.isBloqueada()) {
            throw new RegraNegocioException("Esta tarefa está bloqueada. Desbloqueie antes de concluir.");
        }
        tarefa.setSituacao(Situacao.CONCLUIDA);
        tarefaRepository.salvar(tarefa);
    }

    // O bloqueio pode vir de um motivo escrito, de outra tarefa que precisa terminar antes ou dos dois.
    public void bloquear(Long id, String motivo, Long dependeDeId) {
        Tarefa tarefa = buscar(id);
        if (tarefa.getSituacao() == Situacao.CONCLUIDA) {
            throw new RegraNegocioException("Uma tarefa concluída não pode ser bloqueada.");
        }
        if (tarefa.isBloqueada()) {
            throw new RegraNegocioException("Esta tarefa já está bloqueada.");
        }
        boolean temMotivo = motivo != null && !motivo.isBlank();
        if (!temMotivo && dependeDeId == null) {
            throw new RegraNegocioException("Escolha uma tarefa ou informe o motivo do bloqueio.");
        }
        if (temMotivo) {
            if (motivo.trim().length() > 500) {
                throw new RegraNegocioException("O motivo deve ter no máximo 500 caracteres.");
            }
            tarefa.setMotivoBloqueio(motivo.trim());
        }
        if (dependeDeId != null) {
            tarefa.setDependeDe(buscarDependencia(id, dependeDeId));
            if (!tarefa.isEsperandoOutra()) {
                throw new RegraNegocioException("A tarefa " + dependeDeId + " já foi concluída, não é preciso esperar por ela.");
            }
        }
        tarefaRepository.salvar(tarefa);
    }

    public void desbloquear(Long id) {
        Tarefa tarefa = buscar(id);
        if (!tarefa.isBloqueada()) {
            throw new RegraNegocioException("Esta tarefa não está bloqueada.");
        }
        tarefa.setMotivoBloqueio(null);
        tarefa.setDependeDe(null);
        tarefaRepository.salvar(tarefa);
    }

    public void excluir(Long id) {
        Tarefa tarefa = buscar(id);
        if (tarefa.getSituacao() == Situacao.EM_ANDAMENTO && tarefaRepository.temTarefaEsperando(id)) {
            throw new RegraNegocioException("Outra tarefa depende desta. Desbloqueie a outra antes de excluir.");
        }
        tarefaRepository.excluir(id);
    }

    public boolean estaAtrasada(Tarefa tarefa) {
        return tarefa.getSituacao() == Situacao.EM_ANDAMENTO && jaPassou(tarefa.getDeadline());
    }

    private Responsavel buscarResponsavel(Long id) {
        return responsavelRepository.buscarPorId(id)
                .orElseThrow(() -> new RegraNegocioException("Responsável não encontrado."));
    }

    private Tarefa buscarDependencia(Long id, Long dependeDeId) {
        if (dependeDeId == null) {
            return null;
        }
        Tarefa dependencia = tarefaRepository.buscarPorId(dependeDeId)
                .orElseThrow(() -> new RegraNegocioException("A tarefa escolhida em \"Depende de\" não existe mais."));

        // Segue a fila de espera. Se ela voltar para esta tarefa, uma esperaria a outra para sempre.
        Tarefa proxima = dependencia;
        while (proxima != null) {
            if (proxima.getId().equals(id)) {
                throw new RegraNegocioException("A tarefa " + dependeDeId + " já está esperando esta. Escolha outra.");
            }
            proxima = proxima.isEsperandoOutra() ? buscar(proxima.getDependeDe().getId()) : null;
        }
        return dependencia;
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
