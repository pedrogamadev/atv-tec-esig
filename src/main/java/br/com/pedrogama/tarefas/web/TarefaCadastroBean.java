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
    private List<Tarefa> outrasTarefas;
    private Long dependeDeId;

    @NotNull(message = "Selecione o responsável.")
    private Long responsavelId;

    @PostConstruct
    public void iniciar() {
        responsaveis = tarefaService.listarResponsaveis();
        outrasTarefas = tarefaService.listarOutrasEmAndamento(null);
    }

    public void carregar() {
        if (numero == null || numero.isBlank()) {
            return;
        }
        try {
            tarefa = tarefaService.buscar(Long.valueOf(numero));
            responsavelId = tarefa.getResponsavel().getId();
            outrasTarefas = tarefaService.listarOutrasEmAndamento(tarefa.getId());
            if (tarefa.getDependeDe() != null) {
                dependeDeId = tarefa.getDependeDe().getId();
                // Uma já concluída não vem na lista. Sem ela no campo, salvar apagaria a ligação.
                if (!tarefa.isEsperandoOutra()) {
                    outrasTarefas.add(tarefa.getDependeDe());
                }
            }
        } catch (NumberFormatException | RegraNegocioException e) {
            tarefa = null;
            mostrarErro("Tarefa não encontrada.");
        }
    }

    public String salvar() {
        String mensagemSucesso;
        try {
            if (isEdicao()) {
                tarefaService.atualizar(tarefa, responsavelId, dependeDeId);
                mensagemSucesso = "Tarefa atualizada com sucesso.";
            } else {
                tarefaService.criar(tarefa, responsavelId, dependeDeId);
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

    public Prioridade[] getPrioridades() {
        return Prioridade.values();
    }
}
