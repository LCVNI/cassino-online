package com.uneb.lp3.cassino.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDateTime;

@JsonIgnoreProperties(ignoreUnknown = true)
public record EventoRequestDTO(
        @NotBlank(message = "Os participantes são obrigatórios")
        @Size(max = 200, message = "Os participantes devem ter no máximo 200 caracteres")
        String participantes,

        @NotBlank(message = "A modalidade é obrigatória")
        @Size(max = 50, message = "A modalidade deve ter no máximo 50 caracteres")
        String modalidade,

        @NotNull(message = "A data e hora de início são obrigatórias")
        LocalDateTime dataHoraInicio) {
}
