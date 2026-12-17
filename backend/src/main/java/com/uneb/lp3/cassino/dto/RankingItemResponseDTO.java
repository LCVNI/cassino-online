package com.uneb.lp3.cassino.dto;

import java.math.BigDecimal;

public record RankingItemResponseDTO(
        int posicao,
        Long apostadorId,
        String apostadorNome,
        BigDecimal totalApostado,
        BigDecimal totalPremios,
        BigDecimal lucro,
        long quantidadeApostas) {
}
