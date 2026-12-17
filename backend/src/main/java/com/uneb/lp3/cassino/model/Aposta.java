package com.uneb.lp3.cassino.model;

import com.uneb.lp3.cassino.enums.StatusAposta;
import jakarta.persistence.CascadeType;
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
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "aposta")
public class Aposta {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "apostador_id", nullable = false)
    private Apostador apostador;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "opcao_aposta_id")
    private OpcaoAposta opcaoAposta;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal valor;

    @Column(name = "odd_registrada", nullable = false, precision = 12, scale = 2)
    private BigDecimal oddRegistrada;

    @Column(precision = 12, scale = 2)
    private BigDecimal premio;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 15)
    private StatusAposta status;

    @Column(name = "data_hora", nullable = false)
    private LocalDateTime dataHora;

    @OneToMany(mappedBy = "aposta", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id ASC")
    private List<ApostaSelecao> selecoes = new ArrayList<>();

    public Aposta() {
    }

    public Aposta(
            Apostador apostador,
            OpcaoAposta opcaoAposta,
            BigDecimal valor,
            BigDecimal oddRegistrada,
            BigDecimal premio,
            StatusAposta status,
            LocalDateTime dataHora) {
        this.apostador = apostador;
        this.opcaoAposta = opcaoAposta;
        this.valor = valor != null ? valor.setScale(2, RoundingMode.HALF_UP) : null;
        this.oddRegistrada = oddRegistrada != null ? oddRegistrada.setScale(2, RoundingMode.HALF_UP) : null;
        this.premio = premio != null ? premio.setScale(2, RoundingMode.HALF_UP) : null;
        this.status = status;
        this.dataHora = dataHora;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Apostador getApostador() {
        return apostador;
    }

    public void setApostador(Apostador apostador) {
        this.apostador = apostador;
    }

    public OpcaoAposta getOpcaoAposta() {
        return opcaoAposta;
    }

    public void setOpcaoAposta(OpcaoAposta opcaoAposta) {
        this.opcaoAposta = opcaoAposta;
    }

    public BigDecimal getValor() {
        return valor;
    }

    public void setValor(BigDecimal valor) {
        this.valor = valor != null ? valor.setScale(2, RoundingMode.HALF_UP) : null;
    }

    public BigDecimal getOddRegistrada() {
        return oddRegistrada;
    }

    public void setOddRegistrada(BigDecimal oddRegistrada) {
        this.oddRegistrada = oddRegistrada != null ? oddRegistrada.setScale(2, RoundingMode.HALF_UP) : null;
    }

    public BigDecimal getPremio() {
        return premio;
    }

    public void setPremio(BigDecimal premio) {
        this.premio = premio != null ? premio.setScale(2, RoundingMode.HALF_UP) : null;
    }

    public StatusAposta getStatus() {
        return status;
    }

    public void setStatus(StatusAposta status) {
        this.status = status;
    }

    public LocalDateTime getDataHora() {
        return dataHora;
    }

    public void setDataHora(LocalDateTime dataHora) {
        this.dataHora = dataHora;
    }

    public List<ApostaSelecao> getSelecoes() {
        return selecoes;
    }

    public void setSelecoes(List<ApostaSelecao> selecoes) {
        this.selecoes = selecoes != null ? selecoes : new ArrayList<>();
    }

    public void adicionarSelecao(ApostaSelecao selecao) {
        if (selecao != null) {
            this.selecoes.add(selecao);
            selecao.setAposta(this);
        }
    }

    public boolean isMultipla() {
        return selecoes != null && !selecoes.isEmpty();
    }
}
