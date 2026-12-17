package com.uneb.lp3.cassino.model;

import com.uneb.lp3.cassino.enums.StatusEvento;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "evento")
public class Evento {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 200)
    private String participantes;

    @Column(nullable = false, length = 50)
    private String modalidade;

    @Column(name = "data_hora_inicio", nullable = false)
    private LocalDateTime dataHoraInicio;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 15)
    private StatusEvento status;

    @OneToMany(mappedBy = "evento", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<OpcaoAposta> opcoes = new ArrayList<>();

    public Evento() {
    }

    public Evento(String participantes, String modalidade, LocalDateTime dataHoraInicio, StatusEvento status) {
        this.participantes = participantes;
        this.modalidade = modalidade;
        this.dataHoraInicio = dataHoraInicio;
        this.status = status;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getParticipantes() {
        return participantes;
    }

    public void setParticipantes(String participantes) {
        this.participantes = participantes;
    }

    public String getModalidade() {
        return modalidade;
    }

    public void setModalidade(String modalidade) {
        this.modalidade = modalidade;
    }

    public LocalDateTime getDataHoraInicio() {
        return dataHoraInicio;
    }

    public void setDataHoraInicio(LocalDateTime dataHoraInicio) {
        this.dataHoraInicio = dataHoraInicio;
    }

    public StatusEvento getStatus() {
        return status;
    }

    public void setStatus(StatusEvento status) {
        this.status = status;
    }

    public List<OpcaoAposta> getOpcoes() {
        return opcoes;
    }

    public void adicionarOpcao(OpcaoAposta opcao) {
        this.opcoes.add(opcao);
        opcao.setEvento(this);
    }

    public void removerOpcao(OpcaoAposta opcao) {
        this.opcoes.remove(opcao);
    }
}
