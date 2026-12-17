package com.uneb.lp3.cassino.dto;

public record CsrfResponseDTO(
        String token,
        String headerName,
        String parameterName) {
}
