package com.uneb.lp3.cassino.dto;

import java.math.BigDecimal;

public record LimiteDiarioResumoResponseDTO(
        Long apostadorId,
        BigDecimal limiteDiario,
        BigDecimal apostadoHoje,
        BigDecimal disponivel) {
}
