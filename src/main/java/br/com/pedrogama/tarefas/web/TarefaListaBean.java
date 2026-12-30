package br.com.pedrogama.tarefas.web;

import br.com.pedrogama.tarefas.model.Responsavel;
import br.com.pedrogama.tarefas.model.Situacao;
import br.com.pedrogama.tarefas.model.Tarefa;
import br.com.pedrogama.tarefas.repository.FiltroTarefa;
import br.com.pedrogama.tarefas.service.RegraNegocioException;
import br.com.pedrogama.tarefas.service.TarefaService;
import jakarta.annotation.PostConstruct;
import jakarta.faces.application.FacesMessage;
import jakarta.faces.context.FacesContext;
import jakarta.faces.view.ViewScoped;
import jakarta.inject.Inject;
import jakarta.inject.Named;
import java.io.Serializable;
import java.util.List;

@Named
@ViewScoped
public class TarefaListaBean implements Serializable {

    @Inject
    private TarefaService tarefaService;

    private final FiltroTarefa filtro = new FiltroTarefa();
    private List<Tarefa> tarefas;
    private List<Responsavel> responsaveis;
    private Tarefa tarefaSelecionada;
    private Tarefa tarefaParaBloquear;
    private String motivoBloqueio;
    private Long dependeDeId;
    private List<Tarefa> outrasTarefas;

    @PostConstruct
    public void iniciar() {
        responsaveis = tarefaService.listarResponsaveis();
        buscar();
    }

    public void buscar() {
        tarefas = tarefaService.listar(filtro);
    }

    public void abrirDetalhes(Long id) {
        try {
            tarefaSelecionada = tarefaService.buscar(id);
        } catch (RegraNegocioException e) {
            // Sem tarefa selecionada, a janela não abre.
            tarefaSelecionada = null;
            mostrarErro(null, e.getMessage());
        }
        buscar();
    }

    public void abrirBloqueio(Tarefa tarefa) {
        tarefaParaBloquear = tarefa;
        motivoBloqueio = null;
        dependeDeId = null;
        outrasTarefas = tarefaService.listarOutrasEmAndamento(tarefa.getId());
    }

    public void bloquear() {
        try {
            tarefaService.bloquear(tarefaParaBloquear.getId(), motivoBloqueio, dependeDeId);
            // A janela fica aberta enquanto houver uma tarefa aqui. Com erro ela continua, e a janela não fecha.
            tarefaParaBloquear = null;
            mostrarSucesso("Tarefa bloqueada com sucesso.");
        } catch (RegraNegocioException e) {
            mostrarErro("formBloqueio:motivo", e.getMessage());
        }
        buscar();
    }

    public void desbloquear(Long id) {
        executar(() -> tarefaService.desbloquear(id), "Tarefa desbloqueada com sucesso.");
    }

    public void concluir(Long id) {
        executar(() -> tarefaService.concluir(id), "Tarefa concluída com sucesso.");
    }

    public void excluir(Long id) {
        executar(() -> tarefaService.excluir(id), "Tarefa excluída com sucesso.");
    }

    private void executar(Runnable acao, String mensagemSucesso) {
        try {
            acao.run();
            mostrarSucesso(mensagemSucesso);
        } catch (RegraNegocioException e) {
            mostrarErro(null, e.getMessage());
        }
        buscar();
    }

    private void mostrarSucesso(String texto) {
        FacesContext.getCurrentInstance().addMessage(null, new FacesMessage(texto));
    }

    // Sem campo, a mensagem aparece no topo da página. Com campo, aparece embaixo dele.
    private void mostrarErro(String campo, String texto) {
        FacesContext.getCurrentInstance()
                .addMessage(campo, new FacesMessage(FacesMessage.SEVERITY_ERROR, texto, null));
    }

    public boolean atrasada(Tarefa tarefa) {
        return tarefaService.estaAtrasada(tarefa);
    }

    public FiltroTarefa getFiltro() {
        return filtro;
    }

    public List<Tarefa> getTarefas() {
        return tarefas;
    }

    public Tarefa getTarefaSelecionada() {
        return tarefaSelecionada;
    }

    public Tarefa getTarefaParaBloquear() {
        return tarefaParaBloquear;
    }

    public String getMotivoBloqueio() {
        return motivoBloqueio;
    }

    public void setMotivoBloqueio(String motivoBloqueio) {
        this.motivoBloqueio = motivoBloqueio;
    }

    public Long getDependeDeId() {
        return dependeDeId;
    }

    public void setDependeDeId(Long dependeDeId) {
        this.dependeDeId = dependeDeId;
    }

    public List<Tarefa> getOutrasTarefas() {
        return outrasTarefas;
    }

    public List<Responsavel> getResponsaveis() {
        return responsaveis;
    }

    public Situacao[] getSituacoes() {
        return Situacao.values();
    }
}
