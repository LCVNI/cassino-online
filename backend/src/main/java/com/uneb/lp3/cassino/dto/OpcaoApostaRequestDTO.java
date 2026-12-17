package com.uneb.lp3.cassino.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

@JsonIgnoreProperties(ignoreUnknown = true)
public record OpcaoApostaRequestDTO(
        @NotBlank(message = "A descrição é obrigatória")
        @Size(max = 100, message = "A descrição deve ter no máximo 100 caracteres")
        String descricao,

        @NotNull(message = "A odd é obrigatória")
        @DecimalMin(value = "1.00", inclusive = false, message = "A odd deve ser maior que 1,00")
        @Digits(integer = 4, fraction = 2, message = "A odd deve ter no máximo 4 dígitos inteiros e 2 decimais")
        BigDecimal odd) {
}
