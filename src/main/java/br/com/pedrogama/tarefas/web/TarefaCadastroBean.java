package br.com.pedrogama.tarefas.web;

import br.com.pedrogama.tarefas.model.Prioridade;
import br.com.pedrogama.tarefas.model.Responsavel;
import br.com.pedrogama.tarefas.model.Tarefa;
import br.com.pedrogama.tarefas.service.RegraNegocioException;
import br.com.pedrogama.tarefas.service.TarefaService;
import jakarta.annotation.PostConstruct;
import jakarta.faces.application.FacesMessage;
import jakarta.faces.context.FacesContext;
import jakarta.faces.view.ViewScoped;
import jakarta.inject.Inject;
import jakarta.inject.Named;
import jakarta.validation.constraints.NotNull;
import java.io.Serializable;
import java.util.List;

@Named
@ViewScoped
public class TarefaCadastroBean implements Serializable {

    @Inject
    private TarefaService tarefaService;

    // Fica como texto porque a pessoa pode digitar qualquer coisa na URL.
    private String numero;
    private Tarefa tarefa = new Tarefa();
    private List<Responsavel> responsaveis;

    @NotNull(message = "Selecione o responsável.")
    private Long responsavelId;

    @PostConstruct
    public void iniciar() {
        responsaveis = tarefaService.listarResponsaveis();
    }

    public void carregar() {
        if (numero == null || numero.isBlank()) {
            return;
        }
        try {
            tarefa = tarefaService.buscar(Long.valueOf(numero));
            responsavelId = tarefa.getResponsavel().getId();
        } catch (NumberFormatException | RegraNegocioException e) {
            tarefa = null;
            mostrarErro("Tarefa não encontrada.");
        }
    }

    public String salvar() {
        String mensagemSucesso;
        try {
            if (isEdicao()) {
                tarefaService.atualizar(tarefa, responsavelId);
                mensagemSucesso = "Tarefa atualizada com sucesso.";
            } else {
                tarefaService.criar(tarefa, responsavelId);
                mensagemSucesso = "Tarefa cadastrada com sucesso.";
            }
        } catch (RegraNegocioException e) {
            mostrarErro(e.getMessage());
            return null;
        }

        // Sem o flash a mensagem se perderia no redirecionamento.
        FacesContext contexto = FacesContext.getCurrentInstance();
        contexto.getExternalContext().getFlash().setKeepMessages(true);
        contexto.addMessage(null, new FacesMessage(mensagemSucesso));
        return "index?faces-redirect=true";
    }

    private void mostrarErro(String texto) {
        FacesContext.getCurrentInstance()
                .addMessage(null, new FacesMessage(FacesMessage.SEVERITY_ERROR, texto, null));
    }

    public boolean isEdicao() {
        return tarefa != null && tarefa.getId() != null;
    }

    public String getNumero() {
        return numero;
    }

    public void setNumero(String numero) {
        this.numero = numero;
    }

    public Tarefa getTarefa() {
        return tarefa;
    }

    public Long getResponsavelId() {
        return responsavelId;
    }

    public void setResponsavelId(Long responsavelId) {
        this.responsavelId = responsavelId;
    }

    public List<Responsavel> getResponsaveis() {
        return responsaveis;
    }

    public Prioridade[] getPrioridades() {
        return Prioridade.values();
    }
}
