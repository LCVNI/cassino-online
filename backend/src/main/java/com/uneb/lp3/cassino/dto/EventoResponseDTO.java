package com.uneb.lp3.cassino.dto;

import com.uneb.lp3.cassino.enums.StatusEvento;
import java.time.LocalDateTime;

public record EventoResponseDTO(
        Long id,
        String participantes,
        String modalidade,
        LocalDateTime dataHoraInicio,
        StatusEvento status) {
}
