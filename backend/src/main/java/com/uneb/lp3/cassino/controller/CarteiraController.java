package com.uneb.lp3.cassino.controller;

import com.uneb.lp3.cassino.dto.DepositoRequestDTO;
import com.uneb.lp3.cassino.dto.PageDTO;
import com.uneb.lp3.cassino.dto.TransacaoResponseDTO;
import com.uneb.lp3.cassino.enums.TipoTransacao;
import com.uneb.lp3.cassino.service.CarteiraService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping("/api/apostadores/{id}")
public class CarteiraController {

    private final CarteiraService carteiraService;

    public CarteiraController(CarteiraService carteiraService) {
        this.carteiraService = carteiraService;
    }

    @PostMapping("/depositos")
    @PreAuthorize("hasRole('ADMIN') or @authz.isProprioApostador(#id, authentication)")
    public ResponseEntity<TransacaoResponseDTO> depositar(
            @PathVariable Long id,
            @Valid @RequestBody DepositoRequestDTO dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(carteiraService.depositar(id, dto));
    }

    @GetMapping("/transacoes")
    @PreAuthorize("hasRole('ADMIN') or @authz.isProprioApostador(#id, authentication)")
    public ResponseEntity<PageDTO<TransacaoResponseDTO>> listarExtrato(
            @PathVariable Long id,
            @RequestParam(required = false) TipoTransacao tipo,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate inicio,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fim,
            @RequestParam(defaultValue = "0")
            @PositiveOrZero(message = "O número da página deve ser maior ou igual a zero") int page,
            @RequestParam(defaultValue = "10")
            @Positive(message = "O tamanho da página deve ser maior que zero")
            @Max(value = 100, message = "O tamanho máximo da página é 100") int size) {
        return ResponseEntity.ok(carteiraService.listarExtrato(id, tipo, inicio, fim, page, size));
    }
}
