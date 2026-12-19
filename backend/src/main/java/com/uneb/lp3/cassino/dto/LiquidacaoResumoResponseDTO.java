package com.uneb.lp3.cassino.dto;

import com.uneb.lp3.cassino.enums.StatusEvento;
import java.math.BigDecimal;

public record LiquidacaoResumoResponseDTO(
        Long eventoId,
        StatusEvento statusEvento,
        Long opcaoVencedoraId,
        long ganhas,
        long perdidas,
        BigDecimal totalPago) {
}
