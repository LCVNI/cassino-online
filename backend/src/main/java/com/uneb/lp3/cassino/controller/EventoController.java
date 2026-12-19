package com.uneb.lp3.cassino.controller;

import com.uneb.lp3.cassino.dto.CancelamentoResumoResponseDTO;
import com.uneb.lp3.cassino.dto.EncerramentoEventoRequestDTO;
import com.uneb.lp3.cassino.dto.EventoRequestDTO;
import com.uneb.lp3.cassino.dto.EventoResponseDTO;
import com.uneb.lp3.cassino.dto.LiquidacaoResumoResponseDTO;
import com.uneb.lp3.cassino.dto.PageDTO;
import com.uneb.lp3.cassino.enums.StatusEvento;
import com.uneb.lp3.cassino.service.EventoService;
import com.uneb.lp3.cassino.service.LiquidacaoService;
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
@RequestMapping("/api/eventos")
public class EventoController {

    private final EventoService eventoService;
    private final LiquidacaoService liquidacaoService;

    public EventoController(EventoService eventoService, LiquidacaoService liquidacaoService) {
        this.eventoService = eventoService;
        this.liquidacaoService = liquidacaoService;
    }

    @GetMapping
    public ResponseEntity<PageDTO<EventoResponseDTO>> listar(
            @RequestParam(required = false) StatusEvento status,
            @RequestParam(required = false) String modalidade,
            @RequestParam(defaultValue = "0")
            @PositiveOrZero(message = "O número da página deve ser maior ou igual a zero") int page,
            @RequestParam(defaultValue = "10")
            @Positive(message = "O tamanho da página deve ser maior que zero")
            @Max(value = 100, message = "O tamanho máximo da página é 100") int size) {
        return ResponseEntity.ok(eventoService.listar(status, modalidade, page, size));
    }

    @GetMapping("/{id}")
    public ResponseEntity<EventoResponseDTO> buscarPorId(@PathVariable Long id) {
        return ResponseEntity.ok(eventoService.buscarPorId(id));
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<EventoResponseDTO> criar(@Valid @RequestBody EventoRequestDTO dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(eventoService.criar(dto));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<EventoResponseDTO> atualizar(
            @PathVariable Long id,
            @Valid @RequestBody EventoRequestDTO dto) {
        return ResponseEntity.ok(eventoService.atualizar(id, dto));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> excluir(@PathVariable Long id) {
        eventoService.excluir(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/encerramento")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<LiquidacaoResumoResponseDTO> encerrar(
            @PathVariable Long id,
            @Valid @RequestBody EncerramentoEventoRequestDTO dto) {
        return ResponseEntity.ok(liquidacaoService.encerrar(id, dto.opcaoVencedoraId()));
    }

    @PostMapping("/{id}/cancelamento")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<CancelamentoResumoResponseDTO> cancelar(@PathVariable Long id) {
        return ResponseEntity.ok(liquidacaoService.cancelar(id));
    }
}
