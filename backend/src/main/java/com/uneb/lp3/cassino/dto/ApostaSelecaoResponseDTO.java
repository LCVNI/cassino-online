package com.uneb.lp3.cassino.dto;

import com.uneb.lp3.cassino.enums.StatusAposta;
import java.math.BigDecimal;

public record ApostaSelecaoResponseDTO(
        Long id,
        Long eventoId,
        Long opcaoId,
        String eventoParticipantes,
        String opcaoDescricao,
        BigDecimal oddRegistrada,
        StatusAposta status) {
}
