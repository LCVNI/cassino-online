package com.uneb.lp3.cassino.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

@JsonIgnoreProperties(ignoreUnknown = true)
public record EncerramentoEventoRequestDTO(
        @NotNull(message = "A opção vencedora é obrigatória")
        @Positive(message = "O identificador da opção vencedora deve ser positivo")
        Long opcaoVencedoraId) {
}
