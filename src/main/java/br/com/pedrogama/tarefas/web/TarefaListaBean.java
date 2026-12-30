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
            mostrarErro(e.getMessage());
        }
        buscar();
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
            FacesContext.getCurrentInstance().addMessage(null, new FacesMessage(mensagemSucesso));
        } catch (RegraNegocioException e) {
            mostrarErro(e.getMessage());
        }
        buscar();
    }

    private void mostrarErro(String texto) {
        FacesContext.getCurrentInstance()
                .addMessage(null, new FacesMessage(FacesMessage.SEVERITY_ERROR, texto, null));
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

    public List<Responsavel> getResponsaveis() {
        return responsaveis;
    }

    public Situacao[] getSituacoes() {
        return Situacao.values();
    }
}
