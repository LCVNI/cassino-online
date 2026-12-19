package com.uneb.lp3.cassino.controller;

import com.uneb.lp3.cassino.dto.ApostaRequestDTO;
import com.uneb.lp3.cassino.dto.ApostaResponseDTO;
import com.uneb.lp3.cassino.dto.PageDTO;
import com.uneb.lp3.cassino.enums.StatusAposta;
import com.uneb.lp3.cassino.security.AutorizacaoService;
import com.uneb.lp3.cassino.service.ApostaService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping("/api/apostas")
public class ApostaController {

    private final ApostaService apostaService;
    private final AutorizacaoService autorizacaoService;

    public ApostaController(ApostaService apostaService, AutorizacaoService autorizacaoService) {
        this.apostaService = apostaService;
        this.autorizacaoService = autorizacaoService;
    }

    @GetMapping
    @PreAuthorize("hasRole('USER')")
    public ResponseEntity<PageDTO<ApostaResponseDTO>> listarHistorico(
            @RequestParam(required = false) StatusAposta status,
            @RequestParam(defaultValue = "0")
            @PositiveOrZero(message = "O número da página deve ser maior ou igual a zero") int page,
            @RequestParam(defaultValue = "10")
            @Positive(message = "O tamanho da página deve ser maior que zero")
            @Max(value = 100, message = "O tamanho máximo da página é 100") int size,
            Authentication authentication) {
        Long apostadorId = autorizacaoService.obterApostadorIdAutenticado(authentication);
        return ResponseEntity.ok(apostaService.listarHistorico(apostadorId, status, page, size));
    }

    @PostMapping
    @PreAuthorize("hasRole('USER')")
    public ResponseEntity<ApostaResponseDTO> registrar(
            @Valid @RequestBody ApostaRequestDTO dto,
            Authentication authentication) {
        Long apostadorId = autorizacaoService.obterApostadorIdAutenticado(authentication);
        return ResponseEntity.status(HttpStatus.CREATED).body(apostaService.registrar(apostadorId, dto));
    }
}
