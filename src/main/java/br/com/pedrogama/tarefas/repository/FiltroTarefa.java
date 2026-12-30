package br.com.pedrogama.tarefas.repository;

import br.com.pedrogama.tarefas.model.Situacao;
import java.io.Serializable;

public class FiltroTarefa implements Serializable {

    private Long numero;
    private String texto;
    private Long responsavelId;
    private Situacao situacao = Situacao.EM_ANDAMENTO;

    public Long getNumero() {
        return numero;
    }

    public void setNumero(Long numero) {
        this.numero = numero;
    }

    public String getTexto() {
        return texto;
    }

    public void setTexto(String texto) {
        this.texto = texto;
    }

    public Long getResponsavelId() {
        return responsavelId;
    }

    public void setResponsavelId(Long responsavelId) {
        this.responsavelId = responsavelId;
    }

    public Situacao getSituacao() {
        return situacao;
    }

    public void setSituacao(Situacao situacao) {
        this.situacao = situacao;
    }
}
