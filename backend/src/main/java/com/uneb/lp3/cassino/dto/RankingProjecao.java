package com.uneb.lp3.cassino.dto;

import java.math.BigDecimal;

public interface RankingProjecao {

    Long getApostadorId();

    String getApostadorNome();

    BigDecimal getTotalApostado();

    BigDecimal getTotalPremios();

    BigDecimal getLucro();

    Long getQuantidadeApostas();
}
