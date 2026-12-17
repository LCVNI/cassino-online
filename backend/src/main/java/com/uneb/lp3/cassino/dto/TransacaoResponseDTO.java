package com.uneb.lp3.cassino.dto;

import com.uneb.lp3.cassino.enums.TipoTransacao;
import java.math.BigDecimal;
import java.time.LocalDateTime;

public record TransacaoResponseDTO(
        Long id,
        Long apostadorId,
        Long apostaId,
        TipoTransacao tipo,
        BigDecimal valor,
        BigDecimal saldoApos,
        LocalDateTime dataHora) {
}
