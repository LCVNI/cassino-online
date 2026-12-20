package com.uneb.lp3.cassino.controller;

import com.uneb.lp3.cassino.dto.ApostadorRequestDTO;
import com.uneb.lp3.cassino.dto.ApostadorResponseDTO;
import com.uneb.lp3.cassino.dto.LimiteDiarioRequestDTO;
import com.uneb.lp3.cassino.dto.LimiteDiarioResumoResponseDTO;
import com.uneb.lp3.cassino.dto.PageDTO;
import com.uneb.lp3.cassino.service.ApostadorService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping("/api/apostadores")
public class ApostadorController {

    private final ApostadorService apostadorService;

    public ApostadorController(ApostadorService apostadorService) {
        this.apostadorService = apostadorService;
    }

    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<PageDTO<ApostadorResponseDTO>> listar(
            @RequestParam(required = false) String nome,
            @RequestParam(defaultValue = "0")
            @PositiveOrZero(message = "O número da página deve ser maior ou igual a zero") int page,
            @RequestParam(defaultValue = "10")
            @Positive(message = "O tamanho da página deve ser maior que zero")
            @Max(value = 100, message = "O tamanho máximo da página é 100") int size) {
        return ResponseEntity.ok(apostadorService.listar(nome, page, size));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN') or @authz.isProprioApostador(#id, authentication)")
    public ResponseEntity<ApostadorResponseDTO> buscarPorId(@PathVariable Long id) {
        return ResponseEntity.ok(apostadorService.buscarPorId(id));
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApostadorResponseDTO> criar(@Valid @RequestBody ApostadorRequestDTO dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(apostadorService.criar(dto));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN') or @authz.isProprioApostador(#id, authentication)")
    public ResponseEntity<ApostadorResponseDTO> atualizar(
            @PathVariable Long id,
            @Valid @RequestBody ApostadorRequestDTO dto) {
        return ResponseEntity.ok(apostadorService.atualizar(id, dto));
    }

    @GetMapping("/{id}/limite-diario")
    @PreAuthorize("hasRole('ADMIN') or @authz.isProprioApostador(#id, authentication)")
    public ResponseEntity<LimiteDiarioResumoResponseDTO> consultarLimiteDiario(@PathVariable Long id) {
        return ResponseEntity.ok(apostadorService.consultarLimiteDiario(id));
    }

    @PutMapping("/{id}/limite-diario")
    @PreAuthorize("hasRole('ADMIN') or @authz.isProprioApostador(#id, authentication)")
    public ResponseEntity<ApostadorResponseDTO> definirLimiteDiario(
            @PathVariable Long id,
            @Valid @RequestBody LimiteDiarioRequestDTO dto) {
        return ResponseEntity.ok(apostadorService.definirLimiteDiario(id, dto));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> excluir(@PathVariable Long id) {
        apostadorService.excluir(id);
        return ResponseEntity.noContent().build();
    }
}
