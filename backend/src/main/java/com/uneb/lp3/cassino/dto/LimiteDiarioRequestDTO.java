package com.uneb.lp3.cassino.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Positive;
import java.math.BigDecimal;

@JsonIgnoreProperties(ignoreUnknown = true)
public record LimiteDiarioRequestDTO(
        @Positive(message = "O limite diário deve ser maior que zero")
        @Digits(integer = 10, fraction = 2, message = "O limite diário deve ter no máximo 10 dígitos inteiros e 2 decimais")
        BigDecimal valor) {
}
