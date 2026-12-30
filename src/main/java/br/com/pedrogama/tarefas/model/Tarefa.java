package br.com.pedrogama.tarefas.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.io.Serializable;
import java.time.LocalDate;

@Entity
@Table(name = "tarefa")
public class Tarefa implements Serializable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank(message = "Informe o título.")
    @Size(max = 150, message = "O título deve ter no máximo 150 caracteres.")
    private String titulo;

    @Size(max = 2000, message = "A descrição deve ter no máximo 2000 caracteres.")
    private String descricao;

    @NotNull(message = "Selecione o responsável.")
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "responsavel_id")
    private Responsavel responsavel;

    @NotNull(message = "Selecione a prioridade.")
    @Enumerated(EnumType.STRING)
    private Prioridade prioridade;

    @NotNull(message = "Informe o deadline.")
    private LocalDate deadline;

    @NotNull(message = "Informe a situação.")
    @Enumerated(EnumType.STRING)
    private Situacao situacao;

    @Size(max = 500, message = "O motivo deve ter no máximo 500 caracteres.")
    @Column(name = "motivo_bloqueio")
    private String motivoBloqueio;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "depende_de_id")
    private Tarefa dependeDe;

    public boolean isBloqueada() {
        return motivoBloqueio != null || isEsperandoOutra();
    }

    public boolean isEsperandoOutra() {
        return dependeDe != null && dependeDe.getSituacao() != Situacao.CONCLUIDA;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getTitulo() {
        return titulo;
    }

    public void setTitulo(String titulo) {
        this.titulo = titulo;
    }

    public String getDescricao() {
        return descricao;
    }

    public void setDescricao(String descricao) {
        this.descricao = descricao;
    }

    public Responsavel getResponsavel() {
        return responsavel;
    }

    public void setResponsavel(Responsavel responsavel) {
        this.responsavel = responsavel;
    }

    public Prioridade getPrioridade() {
        return prioridade;
    }

    public void setPrioridade(Prioridade prioridade) {
        this.prioridade = prioridade;
    }

    public LocalDate getDeadline() {
        return deadline;
    }

    public void setDeadline(LocalDate deadline) {
        this.deadline = deadline;
    }

    public Situacao getSituacao() {
        return situacao;
    }

    public void setSituacao(Situacao situacao) {
        this.situacao = situacao;
    }

    public String getMotivoBloqueio() {
        return motivoBloqueio;
    }

    public void setMotivoBloqueio(String motivoBloqueio) {
        this.motivoBloqueio = motivoBloqueio;
    }

    public Tarefa getDependeDe() {
        return dependeDe;
    }

    public void setDependeDe(Tarefa dependeDe) {
        this.dependeDe = dependeDe;
    }
}
