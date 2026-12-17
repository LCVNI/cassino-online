package com.uneb.lp3.cassino.model;

import com.uneb.lp3.cassino.enums.StatusAposta;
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
import jakarta.persistence.UniqueConstraint;
import java.math.BigDecimal;
import java.math.RoundingMode;

@Entity
@Table(
        name = "aposta_selecao",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_aposta_selecao_aposta_opcao",
                columnNames = {"aposta_id", "opcao_aposta_id"}
        )
)
public class ApostaSelecao {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "aposta_id", nullable = false)
    private Aposta aposta;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "opcao_aposta_id", nullable = false)
    private OpcaoAposta opcaoAposta;

    @Column(name = "odd_registrada", nullable = false, precision = 6, scale = 2)
    private BigDecimal oddRegistrada;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 15)
    private StatusAposta status;

    public ApostaSelecao() {
    }

    public ApostaSelecao(
            Aposta aposta,
            OpcaoAposta opcaoAposta,
            BigDecimal oddRegistrada,
            StatusAposta status) {
        this.aposta = aposta;
        this.opcaoAposta = opcaoAposta;
        this.oddRegistrada = oddRegistrada != null ? oddRegistrada.setScale(2, RoundingMode.HALF_UP) : null;
        this.status = status;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Aposta getAposta() {
        return aposta;
    }

    public void setAposta(Aposta aposta) {
        this.aposta = aposta;
    }

    public OpcaoAposta getOpcaoAposta() {
        return opcaoAposta;
    }

    public void setOpcaoAposta(OpcaoAposta opcaoAposta) {
        this.opcaoAposta = opcaoAposta;
    }

    public BigDecimal getOddRegistrada() {
        return oddRegistrada;
    }

    public void setOddRegistrada(BigDecimal oddRegistrada) {
        this.oddRegistrada = oddRegistrada != null ? oddRegistrada.setScale(2, RoundingMode.HALF_UP) : null;
    }

    public StatusAposta getStatus() {
        return status;
    }

    public void setStatus(StatusAposta status) {
        this.status = status;
    }
}
