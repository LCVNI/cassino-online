package com.uneb.lp3.cassino.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.uneb.lp3.cassino.dto.DepositoRequestDTO;
import com.uneb.lp3.cassino.dto.PageDTO;
import com.uneb.lp3.cassino.dto.TransacaoResponseDTO;
import com.uneb.lp3.cassino.dto.mapper.TransacaoMapper;
import com.uneb.lp3.cassino.enums.TipoTransacao;
import com.uneb.lp3.cassino.exception.DadoInvalidoException;
import com.uneb.lp3.cassino.exception.RegistroNaoEncontradoException;
import com.uneb.lp3.cassino.exception.RegraNegocioException;
import com.uneb.lp3.cassino.exception.SaldoInsuficienteException;
import com.uneb.lp3.cassino.model.Apostador;
import com.uneb.lp3.cassino.model.Transacao;
import com.uneb.lp3.cassino.repository.ApostadorRepository;
import com.uneb.lp3.cassino.repository.TransacaoRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

@ExtendWith(MockitoExtension.class)
class CarteiraServiceTest {

    @Mock
    private ApostadorRepository apostadorRepository;

    @Mock
    private TransacaoRepository transacaoRepository;

    private Clock clockFixo;
    private CarteiraService carteiraService;

    @BeforeEach
    void configurar() {
        clockFixo = Clock.fixed(Instant.parse("2026-12-17T15:30:00Z"), ZoneOffset.UTC);
        carteiraService = new CarteiraService(
                apostadorRepository,
                transacaoRepository,
                new TransacaoMapper(),
                clockFixo
        );
    }

    @ParameterizedTest
    @EnumSource(value = TipoTransacao.class, names = {"DEPOSITO", "PREMIO", "ESTORNO"})
    void deveCreditarSaldoERegistrarTransacaoParaTiposDeCredito(TipoTransacao tipoCredito) {
        Apostador apostador = criarApostador(1L, new BigDecimal("100.00"));
        when(apostadorRepository.findById(1L)).thenReturn(Optional.of(apostador));
        when(apostadorRepository.save(any(Apostador.class))).thenAnswer(inv -> inv.getArgument(0));
        when(transacaoRepository.save(any(Transacao.class))).thenAnswer(inv -> {
            Transacao t = inv.getArgument(0);
            t.setId(10L);
            return t;
        });

        Long apostaId = tipoCredito == TipoTransacao.DEPOSITO ? null : 77L;
        Transacao resultado = carteiraService.registrarTransacao(1L, tipoCredito, new BigDecimal("50.5"), apostaId);

        assertThat(apostador.getSaldo()).isEqualByComparingTo("150.50");
        assertThat(resultado.getId()).isEqualTo(10L);
        assertThat(resultado.getTipo()).isEqualTo(tipoCredito);
        assertThat(resultado.getValor()).isEqualByComparingTo("50.50");
        assertThat(resultado.getValor().scale()).isEqualTo(2);
        assertThat(resultado.getSaldoApos()).isEqualByComparingTo("150.50");
        assertThat(resultado.getApostaId()).isEqualTo(apostaId);
        assertThat(resultado.getDataHora()).isEqualTo(LocalDateTime.of(2026, 12, 17, 15, 30, 0));

        verify(apostadorRepository).save(apostador);
        verify(transacaoRepository).save(any(Transacao.class));
    }

    @Test
    void deveDebitarSaldoQuandoSaldoForSuficienteParaAposta() {
        Apostador apostador = criarApostador(2L, new BigDecimal("80.00"));
        when(apostadorRepository.save(any(Apostador.class))).thenAnswer(inv -> inv.getArgument(0));
        when(transacaoRepository.save(any(Transacao.class))).thenAnswer(inv -> {
            Transacao t = inv.getArgument(0);
            t.setId(11L);
            return t;
        });

        Transacao resultado = carteiraService.registrarTransacao(apostador, TipoTransacao.APOSTA, new BigDecimal("80.00"), 42L);

        assertThat(apostador.getSaldo()).isEqualByComparingTo("0.00");
        assertThat(resultado.getTipo()).isEqualTo(TipoTransacao.APOSTA);
        assertThat(resultado.getValor()).isEqualByComparingTo("80.00");
        assertThat(resultado.getSaldoApos()).isEqualByComparingTo("0.00");
        assertThat(resultado.getApostaId()).isEqualTo(42L);
        assertThat(resultado.getDataHora()).isEqualTo(LocalDateTime.of(2026, 12, 17, 15, 30, 0));
    }

    @Test
    void deveLancarSaldoInsuficienteSemAlterarSaldoOuPersistirQuandoDebitoDeixarNegativo() {
        Apostador apostador = criarApostador(3L, new BigDecimal("49.99"));

        assertThatThrownBy(() ->
                carteiraService.registrarTransacao(apostador, TipoTransacao.APOSTA, new BigDecimal("50.00"), 15L))
                .isInstanceOf(SaldoInsuficienteException.class)
                .hasMessage("Saldo insuficiente para realizar a operação");

        assertThat(apostador.getSaldo()).isEqualByComparingTo("49.99");
        verify(apostadorRepository, never()).save(any(Apostador.class));
        verify(transacaoRepository, never()).save(any(Transacao.class));
    }

    @Test
    void deveLancarRegistroNaoEncontradoQuandoApostadorNaoExistirEmRegistrarTransacao() {
        when(apostadorRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() ->
                carteiraService.registrarTransacao(999L, TipoTransacao.DEPOSITO, new BigDecimal("10.00"), null))
                .isInstanceOf(RegistroNaoEncontradoException.class)
                .hasMessage("Registro não encontrado com o id: 999");

        verify(transacaoRepository, never()).save(any(Transacao.class));
    }

    @Test
    void deveRejeitarParametrosNulosEmRegistrarTransacao() {
        Apostador apostador = criarApostador(1L, new BigDecimal("50.00"));

        assertThatThrownBy(() -> carteiraService.registrarTransacao((Apostador) null, TipoTransacao.DEPOSITO, BigDecimal.TEN, null))
                .isInstanceOf(DadoInvalidoException.class);
        assertThatThrownBy(() -> carteiraService.registrarTransacao(apostador, null, BigDecimal.TEN, null))
                .isInstanceOf(DadoInvalidoException.class);
        assertThatThrownBy(() -> carteiraService.registrarTransacao(apostador, TipoTransacao.DEPOSITO, null, null))
                .isInstanceOf(DadoInvalidoException.class);

        verify(apostadorRepository, never()).save(any(Apostador.class));
        verify(transacaoRepository, never()).save(any(Transacao.class));
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "0.00", "-10.00", "0.001", "0.004"})
    void deveRejeitarValoresNaoPositivosOuQueArredondemParaZero(String valorStr) {
        Apostador apostador = criarApostador(1L, new BigDecimal("50.00"));

        assertThatThrownBy(() ->
                carteiraService.registrarTransacao(apostador, TipoTransacao.DEPOSITO, new BigDecimal(valorStr), null))
                .isInstanceOf(DadoInvalidoException.class)
                .hasMessage("O valor da transação deve ser maior que zero");

        verify(apostadorRepository, never()).save(any(Apostador.class));
        verify(transacaoRepository, never()).save(any(Transacao.class));
    }

    @Test
    void deveAceitarDepositoNoLimiteExatoDeDezMilReais() {
        Apostador apostador = criarApostador(5L, new BigDecimal("25.00"));
        when(apostadorRepository.findById(5L)).thenReturn(Optional.of(apostador));
        when(apostadorRepository.save(any(Apostador.class))).thenAnswer(inv -> inv.getArgument(0));
        when(transacaoRepository.save(any(Transacao.class))).thenAnswer(inv -> {
            Transacao t = inv.getArgument(0);
            t.setId(99L);
            return t;
        });

        TransacaoResponseDTO resposta = carteiraService.depositar(5L, new DepositoRequestDTO(new BigDecimal("10000.00")));

        assertThat(resposta.id()).isEqualTo(99L);
        assertThat(resposta.apostadorId()).isEqualTo(5L);
        assertThat(resposta.apostaId()).isNull();
        assertThat(resposta.tipo()).isEqualTo(TipoTransacao.DEPOSITO);
        assertThat(resposta.valor()).isEqualByComparingTo("10000.00");
        assertThat(resposta.saldoApos()).isEqualByComparingTo("10025.00");
        assertThat(resposta.dataHora()).isEqualTo(LocalDateTime.of(2026, 12, 17, 15, 30, 0));
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "0.00", "-0.01", "-50.00", "0.004"})
    void deveRejeitarDepositoNaoPositivoComDadoInvalido(String valorStr) {
        assertThatThrownBy(() -> carteiraService.depositar(1L, new DepositoRequestDTO(new BigDecimal(valorStr))))
                .isInstanceOf(DadoInvalidoException.class)
                .hasMessage("O valor do depósito deve ser maior que zero");

        verify(apostadorRepository, never()).findById(any());
        verify(transacaoRepository, never()).save(any(Transacao.class));
    }

    @Test
    void deveRejeitarDepositoNuloOuAcimaDoLimiteMaximo() {
        assertThatThrownBy(() -> carteiraService.depositar(1L, null))
                .isInstanceOf(DadoInvalidoException.class);
        assertThatThrownBy(() -> carteiraService.depositar(1L, new DepositoRequestDTO(null)))
                .isInstanceOf(DadoInvalidoException.class);

        assertThatThrownBy(() -> carteiraService.depositar(1L, new DepositoRequestDTO(new BigDecimal("10000.01"))))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessage("O valor máximo por depósito é de R$ 10.000,00");

        verify(apostadorRepository, never()).findById(any());
        verify(transacaoRepository, never()).save(any(Transacao.class));
    }

    @Test
    void deveRejeitarPeriodoComInicioPosteriorAFimEmListarExtrato() {
        LocalDate inicio = LocalDate.of(2026, 12, 20);
        LocalDate fim = LocalDate.of(2026, 12, 19);

        assertThatThrownBy(() -> carteiraService.listarExtrato(1L, null, inicio, fim, 0, 10))
                .isInstanceOf(DadoInvalidoException.class)
                .hasMessage("A data de início não pode ser posterior à data de fim");

        verify(apostadorRepository, never()).existsById(any());
        verify(transacaoRepository, never()).buscarExtrato(any(), any(), any(), any(), any());
    }

    @Test
    void deveLancarRegistroNaoEncontradoAoListarExtratoDeApostadorInexistente() {
        when(apostadorRepository.existsById(404L)).thenReturn(false);

        assertThatThrownBy(() -> carteiraService.listarExtrato(404L, null, null, null, 0, 10))
                .isInstanceOf(RegistroNaoEncontradoException.class)
                .hasMessage("Registro não encontrado com o id: 404");

        verify(transacaoRepository, never()).buscarExtrato(any(), any(), any(), any(), any());
    }

    @Test
    void deveConverterPeriodoParaLimiteSuperiorExclusivoEDelegarOrdenacaoParaRepositorio() {
        Apostador apostador = criarApostador(7L, new BigDecimal("200.00"));
        LocalDateTime dt = LocalDateTime.of(2026, 12, 15, 14, 0);
        Transacao transacao = new Transacao(apostador, null, TipoTransacao.DEPOSITO, new BigDecimal("200.00"), new BigDecimal("200.00"), dt);
        transacao.setId(55L);

        LocalDate inicio = LocalDate.of(2026, 12, 10);
        LocalDate fim = LocalDate.of(2026, 12, 15);
        LocalDateTime inicioEsperado = LocalDateTime.of(2026, 12, 10, 0, 0);
        LocalDateTime fimExclusivoEsperado = LocalDateTime.of(2026, 12, 16, 0, 0);
        Pageable pageableEsperado = PageRequest.of(
                0,
                10,
                Sort.by(Sort.Order.desc("dataHora"), Sort.Order.desc("id"))
        );

        when(apostadorRepository.existsById(7L)).thenReturn(true);
        Page<Transacao> pagina = new PageImpl<>(List.of(transacao), pageableEsperado, 1);
        when(transacaoRepository.buscarExtrato(
                eq(7L),
                eq(TipoTransacao.DEPOSITO),
                eq(inicioEsperado),
                eq(fimExclusivoEsperado),
                any(Pageable.class)))
                .thenReturn(pagina);

        PageDTO<TransacaoResponseDTO> resultado = carteiraService.listarExtrato(
                7L, TipoTransacao.DEPOSITO, inicio, fim, 0, 10);

        ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);
        verify(transacaoRepository).buscarExtrato(
                eq(7L),
                eq(TipoTransacao.DEPOSITO),
                eq(inicioEsperado),
                eq(fimExclusivoEsperado),
                pageableCaptor.capture());

        assertThat(pageableCaptor.getValue().getSort())
                .isEqualTo(Sort.by(Sort.Order.desc("dataHora"), Sort.Order.desc("id")));
        assertThat(resultado.content()).hasSize(1);
        assertThat(resultado.content().get(0).id()).isEqualTo(55L);
        assertThat(resultado.content().get(0).apostadorId()).isEqualTo(7L);
        assertThat(resultado.content().get(0).saldoApos()).isEqualByComparingTo("200.00");
        assertThat(resultado.totalElements()).isEqualTo(1L);
        assertThat(resultado.totalPages()).isEqualTo(1);
    }

    private Apostador criarApostador(Long id, BigDecimal saldo) {
        Apostador apostador = new Apostador(
                "Apostador Teste",
                "teste@cassino.com",
                LocalDate.of(1995, 3, 20),
                saldo);
        apostador.setId(id);
        apostador.setVersao(0L);
        return apostador;
    }
}
