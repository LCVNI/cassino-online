package com.uneb.lp3.cassino.dto;

import com.uneb.lp3.cassino.enums.Role;

public record AuthUserResponseDTO(
        boolean autenticado,
        String username,
        Role role,
        Long apostadorId) {
}
