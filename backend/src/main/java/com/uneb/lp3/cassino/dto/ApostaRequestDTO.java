package com.uneb.lp3.cassino.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.uneb.lp3.cassino.dto.validation.ValidApostaRequest;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.math.BigDecimal;
import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
@ValidApostaRequest
public record ApostaRequestDTO(
        @Positive(message = "O identificador da opção de aposta deve ser positivo")
        Long opcaoId,

        List<
                @NotNull(message = "O identificador da opção de aposta é obrigatório")
                @Positive(message = "O identificador da opção de aposta deve ser positivo")
                Long> opcaoIds,

        @NotNull(message = "O valor da aposta é obrigatório")
        @DecimalMin(value = "1.00", message = "O valor da aposta deve estar entre R$ 1,00 e R$ 1.000,00")
        @DecimalMax(value = "1000.00", message = "O valor da aposta deve estar entre R$ 1,00 e R$ 1.000,00")
        @Digits(integer = 4, fraction = 2, message = "O valor da aposta deve ter no máximo 4 dígitos inteiros e 2 decimais")
        BigDecimal valor) {

    public ApostaRequestDTO(Long opcaoId, BigDecimal valor) {
        this(opcaoId, null, valor);
    }

    public static ApostaRequestDTO multipla(List<Long> opcaoIds, BigDecimal valor) {
        return new ApostaRequestDTO(null, opcaoIds, valor);
    }
}
