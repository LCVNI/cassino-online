package com.uneb.lp3.cassino.model;

import com.uneb.lp3.cassino.enums.TipoTransacao;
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
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;

@Entity
@Table(name = "transacao")
public class Transacao {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "apostador_id", nullable = false)
    private Apostador apostador;

    @Column(name = "aposta_id")
    private Long apostaId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 15)
    private TipoTransacao tipo;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal valor;

    @Column(name = "saldo_apos", nullable = false, precision = 12, scale = 2)
    private BigDecimal saldoApos;

    @Column(name = "data_hora", nullable = false)
    private LocalDateTime dataHora;

    public Transacao() {
    }

    public Transacao(
            Apostador apostador,
            Long apostaId,
            TipoTransacao tipo,
            BigDecimal valor,
            BigDecimal saldoApos,
            LocalDateTime dataHora) {
        this.apostador = apostador;
        this.apostaId = apostaId;
        this.tipo = tipo;
        this.valor = valor != null ? valor.setScale(2, RoundingMode.HALF_UP) : null;
        this.saldoApos = saldoApos != null ? saldoApos.setScale(2, RoundingMode.HALF_UP) : null;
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

    public Long getApostaId() {
        return apostaId;
    }

    public void setApostaId(Long apostaId) {
        this.apostaId = apostaId;
    }

    public TipoTransacao getTipo() {
        return tipo;
    }

    public void setTipo(TipoTransacao tipo) {
        this.tipo = tipo;
    }

    public BigDecimal getValor() {
        return valor;
    }

    public void setValor(BigDecimal valor) {
        this.valor = valor;
    }

    public BigDecimal getSaldoApos() {
        return saldoApos;
    }

    public void setSaldoApos(BigDecimal saldoApos) {
        this.saldoApos = saldoApos;
    }

    public LocalDateTime getDataHora() {
        return dataHora;
    }

    public void setDataHora(LocalDateTime dataHora) {
        this.dataHora = dataHora;
    }
}
