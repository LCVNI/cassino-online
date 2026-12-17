package com.uneb.lp3.cassino.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.uneb.lp3.cassino.dto.PageDTO;
import com.uneb.lp3.cassino.dto.RankingItemResponseDTO;
import com.uneb.lp3.cassino.dto.RankingProjecao;
import com.uneb.lp3.cassino.exception.DadoInvalidoException;
import com.uneb.lp3.cassino.repository.ApostaRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

@ExtendWith(MockitoExtension.class)
class RankingServiceTest {

    @Mock
    private ApostaRepository apostaRepository;

    private Clock clockFixo;
    private RankingService rankingService;

    @BeforeEach
    void configurar() {
        clockFixo = Clock.fixed(Instant.parse("2026-12-17T12:00:00Z"), ZoneOffset.UTC);
        rankingService = new RankingService(apostaRepository, clockFixo);
    }

    @Test
    void deveAssumirMesCorrenteQuandoInicioEFimForemNulos() {
        RankingProjecao projecao = criarProjecao(
                4L, "Carlos Souza", new BigDecimal("100"), new BigDecimal("190"), new BigDecimal("90"), 1L);
        Pageable esperado = PageRequest.of(0, 10);
        when(apostaRepository.buscarRanking(any(), any(), any()))
                .thenReturn(new PageImpl<>(List.of(projecao), esperado, 1));

        PageDTO<RankingItemResponseDTO> resultado = rankingService.consultarRanking(null, null, 0, 10);

        ArgumentCaptor<LocalDateTime> inicioCaptor = ArgumentCaptor.forClass(LocalDateTime.class);
        ArgumentCaptor<LocalDateTime> fimCaptor = ArgumentCaptor.forClass(LocalDateTime.class);
        ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);

        verify(apostaRepository).buscarRanking(inicioCaptor.capture(), fimCaptor.capture(), pageableCaptor.capture());

        assertThat(inicioCaptor.getValue()).isEqualTo(LocalDateTime.of(2026, 12, 1, 0, 0, 0));
        assertThat(fimCaptor.getValue()).isEqualTo(LocalDateTime.of(2027, 1, 1, 0, 0, 0));
        assertThat(pageableCaptor.getValue().getPageNumber()).isEqualTo(0);
        assertThat(pageableCaptor.getValue().getPageSize()).isEqualTo(10);
        assertThat(pageableCaptor.getValue().getSort()).isEqualTo(Sort.unsorted());

        assertThat(resultado.content()).hasSize(1);
        RankingItemResponseDTO item = resultado.content().get(0);
        assertThat(item.posicao()).isEqualTo(1);
        assertThat(item.apostadorId()).isEqualTo(4L);
        assertThat(item.apostadorNome()).isEqualTo("Carlos Souza");
        assertThat(item.totalApostado()).isEqualByComparingTo("100.00");
        assertThat(item.totalApostado().scale()).isEqualTo(2);
        assertThat(item.totalPremios()).isEqualByComparingTo("190.00");
        assertThat(item.totalPremios().scale()).isEqualTo(2);
        assertThat(item.lucro()).isEqualByComparingTo("90.00");
        assertThat(item.lucro().scale()).isEqualTo(2);
        assertThat(item.quantidadeApostas()).isEqualTo(1L);
    }

    @Test
    void deveFiltrarPorPeriodoExplicitoInicioEFim() {
        LocalDate inicio = LocalDate.of(2026, 11, 1);
        LocalDate fim = LocalDate.of(2026, 11, 30);
        Pageable esperado = PageRequest.of(0, 10);
        when(apostaRepository.buscarRanking(any(), any(), any()))
                .thenReturn(new PageImpl<>(List.of(), esperado, 0));

        rankingService.consultarRanking(inicio, fim, 0, 10);

        verify(apostaRepository).buscarRanking(
                LocalDateTime.of(2026, 11, 1, 0, 0, 0),
                LocalDateTime.of(2026, 12, 1, 0, 0, 0),
                esperado
        );
    }

    @Test
    void devePermitirApenasInicioOuApenasFim() {
        Pageable esperado = PageRequest.of(0, 5);
        when(apostaRepository.buscarRanking(any(), any(), any()))
                .thenReturn(new PageImpl<>(List.of(), esperado, 0));

        rankingService.consultarRanking(LocalDate.of(2026, 12, 10), null, 0, 5);
        verify(apostaRepository).buscarRanking(LocalDateTime.of(2026, 12, 10, 0, 0, 0), null, esperado);

        rankingService.consultarRanking(null, LocalDate.of(2026, 12, 15), 0, 5);
        verify(apostaRepository).buscarRanking(null, LocalDateTime.of(2026, 12, 16, 0, 0, 0), esperado);
    }

    @Test
    void deveLancarDadoInvalidoQuandoInicioForPosteriorAFim() {
        LocalDate inicio = LocalDate.of(2026, 12, 20);
        LocalDate fim = LocalDate.of(2026, 12, 10);

        assertThatThrownBy(() -> rankingService.consultarRanking(inicio, fim, 0, 10))
                .isInstanceOf(DadoInvalidoException.class)
                .hasMessage("A data de início não pode ser posterior à data de fim");

        verify(apostaRepository, never()).buscarRanking(any(), any(), any());
    }

    @Test
    void deveCalcularPosicaoComOffsetDePaginaENormalizarLucroNegativo() {
        RankingProjecao p1 = criarProjecao(
                2L, "João Santos", new BigDecimal("150.0"), new BigDecimal("190.0"), new BigDecimal("40.0"), 2L);
        RankingProjecao p2 = criarProjecao(
                3L, "Ana Oliveira", new BigDecimal("60.0"), BigDecimal.ZERO, new BigDecimal("-60.0"), 1L);

        Pageable pageable = PageRequest.of(1, 2);
        Page<RankingProjecao> pagina = new PageImpl<>(List.of(p1, p2), pageable, 4);
        when(apostaRepository.buscarRanking(any(), any(), any())).thenReturn(pagina);

        PageDTO<RankingItemResponseDTO> resultado = rankingService.consultarRanking(
                LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31), 1, 2);

        assertThat(resultado.totalElements()).isEqualTo(4L);
        assertThat(resultado.totalPages()).isEqualTo(2);
        assertThat(resultado.content()).hasSize(2);

        RankingItemResponseDTO item1 = resultado.content().get(0);
        assertThat(item1.posicao()).isEqualTo(3);
        assertThat(item1.lucro()).isEqualByComparingTo("40.00");

        RankingItemResponseDTO item2 = resultado.content().get(1);
        assertThat(item2.posicao()).isEqualTo(4);
        assertThat(item2.totalApostado()).isEqualByComparingTo("60.00");
        assertThat(item2.totalPremios()).isEqualByComparingTo("0.00");
        assertThat(item2.lucro()).isEqualByComparingTo("-60.00");
        assertThat(item2.lucro().scale()).isEqualTo(2);
        assertThat(item2.quantidadeApostas()).isEqualTo(1L);
    }

    private RankingProjecao criarProjecao(
            Long apostadorId,
            String nome,
            BigDecimal totalApostado,
            BigDecimal totalPremios,
            BigDecimal lucro,
            Long quantidadeApostas) {
        RankingProjecao projecao = mock(RankingProjecao.class);
        when(projecao.getApostadorId()).thenReturn(apostadorId);
        when(projecao.getApostadorNome()).thenReturn(nome);
        when(projecao.getTotalApostado()).thenReturn(totalApostado);
        when(projecao.getTotalPremios()).thenReturn(totalPremios);
        when(projecao.getLucro()).thenReturn(lucro);
        when(projecao.getQuantidadeApostas()).thenReturn(quantidadeApostas);
        return projecao;
    }
}
