package com.uneb.lp3.cassino.dto;

import java.math.BigDecimal;

public record OpcaoApostaResponseDTO(
        Long id,
        Long eventoId,
        String descricao,
        BigDecimal odd) {
}
