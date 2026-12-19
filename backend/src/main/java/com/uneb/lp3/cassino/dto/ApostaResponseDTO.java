package com.uneb.lp3.cassino.dto;

import com.uneb.lp3.cassino.enums.StatusAposta;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record ApostaResponseDTO(
        Long id,
        Long apostadorId,
        Long eventoId,
        Long opcaoId,
        String eventoParticipantes,
        String opcaoDescricao,
        BigDecimal valor,
        BigDecimal oddRegistrada,
        BigDecimal retornoPotencial,
        BigDecimal premio,
        StatusAposta status,
        LocalDateTime dataHora,
        boolean multipla,
        List<ApostaSelecaoResponseDTO> selecoes) {

    public ApostaResponseDTO {
        selecoes = selecoes != null ? List.copyOf(selecoes) : List.of();
    }

    public ApostaResponseDTO(
            Long id,
            Long apostadorId,
            Long eventoId,
            Long opcaoId,
            String eventoParticipantes,
            String opcaoDescricao,
            BigDecimal valor,
            BigDecimal oddRegistrada,
            BigDecimal retornoPotencial,
            BigDecimal premio,
            StatusAposta status,
            LocalDateTime dataHora) {
        this(
                id,
                apostadorId,
                eventoId,
                opcaoId,
                eventoParticipantes,
                opcaoDescricao,
                valor,
                oddRegistrada,
                retornoPotencial,
                premio,
                status,
                dataHora,
                false,
                List.of()
        );
    }
}
