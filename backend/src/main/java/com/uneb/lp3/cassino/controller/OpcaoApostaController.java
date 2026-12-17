package com.uneb.lp3.cassino.controller;

import com.uneb.lp3.cassino.dto.OpcaoApostaRequestDTO;
import com.uneb.lp3.cassino.dto.OpcaoApostaResponseDTO;
import com.uneb.lp3.cassino.service.OpcaoApostaService;
import jakarta.validation.Valid;
import java.util.List;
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
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping("/api")
public class OpcaoApostaController {

    private final OpcaoApostaService opcaoApostaService;

    public OpcaoApostaController(OpcaoApostaService opcaoApostaService) {
        this.opcaoApostaService = opcaoApostaService;
    }

    @GetMapping("/eventos/{eventoId}/opcoes")
    public ResponseEntity<List<OpcaoApostaResponseDTO>> listarPorEvento(@PathVariable Long eventoId) {
        return ResponseEntity.ok(opcaoApostaService.listarPorEvento(eventoId));
    }

    @PostMapping("/eventos/{eventoId}/opcoes")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<OpcaoApostaResponseDTO> criar(
            @PathVariable Long eventoId,
            @Valid @RequestBody OpcaoApostaRequestDTO dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(opcaoApostaService.criar(eventoId, dto));
    }

    @PutMapping("/opcoes/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<OpcaoApostaResponseDTO> atualizar(
            @PathVariable Long id,
            @Valid @RequestBody OpcaoApostaRequestDTO dto) {
        return ResponseEntity.ok(opcaoApostaService.atualizar(id, dto));
    }

    @DeleteMapping("/opcoes/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> excluir(@PathVariable Long id) {
        opcaoApostaService.excluir(id);
        return ResponseEntity.noContent().build();
    }
}
