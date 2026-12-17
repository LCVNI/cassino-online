package com.uneb.lp3.cassino.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

public record ApostadorResponseDTO(
        Long id,
        String nome,
        String email,
        LocalDate dataNascimento,
        BigDecimal saldo,
        BigDecimal limiteDiario) {
}
