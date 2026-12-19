package com.uneb.lp3.cassino.dto;

import com.uneb.lp3.cassino.enums.StatusEvento;
import java.math.BigDecimal;

public record CancelamentoResumoResponseDTO(
        Long eventoId,
        StatusEvento statusEvento,
        long anuladas,
        BigDecimal totalEstornado) {
}
