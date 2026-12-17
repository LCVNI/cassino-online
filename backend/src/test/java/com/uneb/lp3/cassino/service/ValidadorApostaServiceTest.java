package com.uneb.lp3.cassino.service;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.uneb.lp3.cassino.enums.StatusEvento;
import com.uneb.lp3.cassino.exception.DadoInvalidoException;
import com.uneb.lp3.cassino.exception.EventoNaoAbertoException;
import com.uneb.lp3.cassino.exception.LimiteDiarioExcedidoException;
import com.uneb.lp3.cassino.exception.RegraNegocioException;
import com.uneb.lp3.cassino.exception.SaldoInsuficienteException;
import com.uneb.lp3.cassino.model.Apostador;
import com.uneb.lp3.cassino.model.Evento;
import com.uneb.lp3.cassino.model.OpcaoAposta;
import com.uneb.lp3.cassino.repository.ApostaRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ValidadorApostaServiceTest {

    @Mock
    private ApostaRepository apostaRepository;

    private Clock clockFixo;
    private LocalDateTime agora;
    private ValidadorApostaService validador;

    @BeforeEach
    void configurar() {
        clockFixo = Clock.fixed(Instant.parse("2026-12-17T18:00:00Z"), ZoneOffset.UTC);
        agora = LocalDateTime.now(clockFixo);
        validador = new ValidadorApostaService(apostaRepository, clockFixo);
    }

    @ParameterizedTest
    @ValueSource(strings = {"1.00", "50.00", "50.000", "1000.00"})
    void deveValidarApostaDentroDosLimitesEComSaldoSuficiente(String valorStr) {
        Apostador apostador = criarApostador(new BigDecimal("1000.00"));
        OpcaoAposta opcao = criarOpcao(StatusEvento.ABERTO, agora.plusSeconds(1), new BigDecimal("1.01"));

        assertThatCode(() -> validador.validar(apostador, opcao, new BigDecimal(valorStr)))
                .doesNotThrowAnyException();

        verify(apostaRepository, never()).somarValorApostadoNoPeriodo(anyLong(), any(), any());
    }

    @Test
    void deveValidarQuandoSaldoForExatamenteIgualAoValorDaAposta() {
        Apostador apostador = criarApostador(new BigDecimal("250.00"));
        OpcaoAposta opcao = criarOpcao(StatusEvento.ABERTO, agora.plusMinutes(5), new BigDecimal("2.15"));

        assertThatCode(() -> validador.validar(apostador, opcao, new BigDecimal("250.00")))
                .doesNotThrowAnyException();
    }

    @Test
    void deveRejeitarValorNuloComDadoInvalido() {
        Apostador apostador = criarApostador(new BigDecimal("100.00"));
        OpcaoAposta opcao = criarOpcao(StatusEvento.ABERTO, agora.plusHours(1), new BigDecimal("2.00"));

        assertThatThrownBy(() -> validador.validar(apostador, opcao, null))
                .isInstanceOf(DadoInvalidoException.class)
                .hasMessage("O valor da aposta é obrigatório");
    }

    @ParameterizedTest
    @ValueSource(strings = {"1.001", "10.123", "0.001"})
    void deveRejeitarValorComMaisDeDuasCasasDecimais(String valorStr) {
        Apostador apostador = criarApostador(new BigDecimal("500.00"));
        OpcaoAposta opcao = criarOpcao(StatusEvento.ABERTO, agora.plusHours(1), new BigDecimal("2.00"));

        assertThatThrownBy(() -> validador.validar(apostador, opcao, new BigDecimal(valorStr)))
                .isInstanceOf(DadoInvalidoException.class)
                .hasMessage("O valor da aposta deve ter no máximo 2 casas decimais");
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "0.00", "0.50", "0.99", "-10.00", "1000.01"})
    void deveRejeitarValorForaDosLimitesDaRn05(String valorStr) {
        Apostador apostador = criarApostador(new BigDecimal("2000.00"));
        OpcaoAposta opcao = criarOpcao(StatusEvento.ABERTO, agora.plusHours(1), new BigDecimal("2.00"));

        assertThatThrownBy(() -> validador.validar(apostador, opcao, new BigDecimal(valorStr)))
                .isInstanceOf(DadoInvalidoException.class)
                .hasMessage("O valor da aposta deve estar entre R$ 1,00 e R$ 1.000,00");
    }

    @ParameterizedTest
    @MethodSource("oddsInvalidas")
    void deveRejeitarOpcaoComOddMenorOuIgualAUm(BigDecimal oddInvalida) {
        Apostador apostador = criarApostador(new BigDecimal("100.00"));
        OpcaoAposta opcao = criarOpcao(StatusEvento.ABERTO, agora.plusHours(1), oddInvalida);

        assertThatThrownBy(() -> validador.validar(apostador, opcao, new BigDecimal("10.00")))
                .isInstanceOf(DadoInvalidoException.class)
                .hasMessage("A odd da opção de aposta deve ser maior que 1,00");
    }

    @Test
    void deveRejeitarOpcaoNula() {
        Apostador apostador = criarApostador(new BigDecimal("100.00"));

        assertThatThrownBy(() -> validador.validar(apostador, null, new BigDecimal("10.00")))
                .isInstanceOf(DadoInvalidoException.class)
                .hasMessage("A odd da opção de aposta deve ser maior que 1,00");
    }

    @ParameterizedTest
    @EnumSource(value = StatusEvento.class, names = {"ENCERRADO", "CANCELADO"})
    void deveRejeitarEventoNaoAberto(StatusEvento statusBloqueado) {
        Apostador apostador = criarApostador(new BigDecimal("100.00"));
        OpcaoAposta opcao = criarOpcao(statusBloqueado, agora.plusHours(1), new BigDecimal("2.00"));

        assertThatThrownBy(() -> validador.validar(apostador, opcao, new BigDecimal("10.00")))
                .isInstanceOf(EventoNaoAbertoException.class)
                .hasMessage("Não é possível apostar em um evento que não está aberto");
    }

    @Test
    void deveRejeitarOpcaoSemEventoAssociado() {
        Apostador apostador = criarApostador(new BigDecimal("100.00"));
        OpcaoAposta opcao = new OpcaoAposta(null, "Vitória", new BigDecimal("2.00"));

        assertThatThrownBy(() -> validador.validar(apostador, opcao, new BigDecimal("10.00")))
                .isInstanceOf(EventoNaoAbertoException.class)
                .hasMessage("Não é possível apostar em um evento que não está aberto");
    }

    @Test
    void deveRejeitarEventoQueIniciaExatamenteNoInstanteAtualOuNoPassado() {
        Apostador apostador = criarApostador(new BigDecimal("100.00"));
        OpcaoAposta opcaoNoLimite = criarOpcao(StatusEvento.ABERTO, agora, new BigDecimal("2.00"));
        OpcaoAposta opcaoNoPassado = criarOpcao(StatusEvento.ABERTO, agora.minusSeconds(1), new BigDecimal("2.00"));
        OpcaoAposta opcaoSemData = criarOpcao(StatusEvento.ABERTO, null, new BigDecimal("2.00"));

        assertThatThrownBy(() -> validador.validar(apostador, opcaoNoLimite, new BigDecimal("10.00")))
                .isInstanceOf(EventoNaoAbertoException.class)
                .hasMessage("Não é possível apostar em um evento que já iniciou");

        assertThatThrownBy(() -> validador.validar(apostador, opcaoNoPassado, new BigDecimal("10.00")))
                .isInstanceOf(EventoNaoAbertoException.class)
                .hasMessage("Não é possível apostar em um evento que já iniciou");

        assertThatThrownBy(() -> validador.validar(apostador, opcaoSemData, new BigDecimal("10.00")))
                .isInstanceOf(EventoNaoAbertoException.class)
                .hasMessage("Não é possível apostar em um evento que já iniciou");
    }

    @Test
    void deveRejeitarQuandoSaldoForInsuficienteOuNulo() {
        OpcaoAposta opcao = criarOpcao(StatusEvento.ABERTO, agora.plusHours(1), new BigDecimal("2.00"));
        Apostador saldoMenor = criarApostador(new BigDecimal("49.99"));
        Apostador saldoNulo = criarApostador(null);

        assertThatThrownBy(() -> validador.validar(saldoMenor, opcao, new BigDecimal("50.00")))
                .isInstanceOf(SaldoInsuficienteException.class)
                .hasMessage("Saldo insuficiente para realizar a aposta");

        assertThatThrownBy(() -> validador.validar(saldoNulo, opcao, new BigDecimal("10.00")))
                .isInstanceOf(SaldoInsuficienteException.class)
                .hasMessage("Saldo insuficiente para realizar a aposta");

        assertThatThrownBy(() -> validador.validar(null, opcao, new BigDecimal("10.00")))
                .isInstanceOf(SaldoInsuficienteException.class)
                .hasMessage("Saldo insuficiente para realizar a aposta");
    }

    @Test
    void deveValidarQuandoSomaNoDiaForIgualAoLimiteDiario() {
        Apostador apostador = criarApostador(new BigDecimal("500.00"));
        apostador.setLimiteDiario(new BigDecimal("200.00"));
        OpcaoAposta opcao = criarOpcao(StatusEvento.ABERTO, agora.plusHours(1), new BigDecimal("2.00"));

        LocalDateTime inicioDia = LocalDate.of(2026, 12, 17).atStartOfDay();
        LocalDateTime fimExclusivo = LocalDate.of(2026, 12, 18).atStartOfDay();
        when(apostaRepository.somarValorApostadoNoPeriodo(1L, inicioDia, fimExclusivo))
                .thenReturn(new BigDecimal("150.00"));

        assertThatCode(() -> validador.validar(apostador, opcao, new BigDecimal("50.00")))
                .doesNotThrowAnyException();

        verify(apostaRepository).somarValorApostadoNoPeriodo(1L, inicioDia, fimExclusivo);
    }

    @Test
    void deveRejeitarComLimiteDiarioExcedidoQuandoSomaNoDiaUltrapassarLimite() {
        Apostador apostador = criarApostador(new BigDecimal("500.00"));
        apostador.setLimiteDiario(new BigDecimal("200.00"));
        OpcaoAposta opcao = criarOpcao(StatusEvento.ABERTO, agora.plusHours(1), new BigDecimal("2.00"));

        LocalDateTime inicioDia = LocalDate.of(2026, 12, 17).atStartOfDay();
        LocalDateTime fimExclusivo = LocalDate.of(2026, 12, 18).atStartOfDay();
        when(apostaRepository.somarValorApostadoNoPeriodo(1L, inicioDia, fimExclusivo))
                .thenReturn(new BigDecimal("150.01"));

        assertThatThrownBy(() -> validador.validar(apostador, opcao, new BigDecimal("50.00")))
                .isInstanceOf(LimiteDiarioExcedidoException.class)
                .hasMessage("Limite diário de apostas excedido");
    }

    @Test
    void devePriorizarSaldoInsuficienteAntesDeVerificarLimiteDiario() {
        Apostador apostador = criarApostador(new BigDecimal("20.00"));
        apostador.setLimiteDiario(new BigDecimal("10.00"));
        OpcaoAposta opcao = criarOpcao(StatusEvento.ABERTO, agora.plusHours(1), new BigDecimal("2.00"));

        assertThatThrownBy(() -> validador.validar(apostador, opcao, new BigDecimal("50.00")))
                .isInstanceOf(SaldoInsuficienteException.class)
                .hasMessage("Saldo insuficiente para realizar a aposta");

        verify(apostaRepository, never()).somarValorApostadoNoPeriodo(anyLong(), any(), any());
    }

    @Test
    void deveTratarSomaNulaDoRepositorioComoZeroAoValidarLimiteDiario() {
        Apostador apostador = criarApostador(new BigDecimal("500.00"));
        apostador.setLimiteDiario(new BigDecimal("100.00"));
        OpcaoAposta opcao = criarOpcao(StatusEvento.ABERTO, agora.plusHours(1), new BigDecimal("2.00"));

        LocalDateTime inicioDia = LocalDate.of(2026, 12, 17).atStartOfDay();
        LocalDateTime fimExclusivo = LocalDate.of(2026, 12, 18).atStartOfDay();
        when(apostaRepository.somarValorApostadoNoPeriodo(1L, inicioDia, fimExclusivo)).thenReturn(null);

        assertThatCode(() -> validador.validar(apostador, opcao, new BigDecimal("100.00")))
                .doesNotThrowAnyException();

        assertThatThrownBy(() -> validador.validar(apostador, opcao, new BigDecimal("100.01")))
                .isInstanceOf(LimiteDiarioExcedidoException.class)
                .hasMessage("Limite diário de apostas excedido");
    }

    @Test
    void deveValidarApostaMultiplaQuandoTodasAsSelecoesESaldoForemValidos() {
        Apostador apostador = criarApostador(new BigDecimal("200.00"));
        apostador.setLimiteDiario(new BigDecimal("150.00"));
        OpcaoAposta opcao1 = criarOpcao(10L, 20L, StatusEvento.ABERTO, agora.plusHours(1), new BigDecimal("2.10"));
        OpcaoAposta opcao2 = criarOpcao(11L, 21L, StatusEvento.ABERTO, agora.plusHours(2), new BigDecimal("1.85"));

        LocalDateTime inicioDia = LocalDate.of(2026, 12, 17).atStartOfDay();
        LocalDateTime fimExclusivo = LocalDate.of(2026, 12, 18).atStartOfDay();
        when(apostaRepository.somarValorApostadoNoPeriodo(1L, inicioDia, fimExclusivo))
                .thenReturn(new BigDecimal("100.00"));

        assertThatCode(() -> validador.validarMultipla(apostador, List.of(opcao1, opcao2), new BigDecimal("50.00")))
                .doesNotThrowAnyException();
    }

    @Test
    void deveRejeitarApostaMultiplaComMenosDeDuasSelecoesOuComOpcaoNulaOuOddInvalida() {
        Apostador apostador = criarApostador(new BigDecimal("200.00"));
        OpcaoAposta valida = criarOpcao(10L, 20L, StatusEvento.ABERTO, agora.plusHours(1), new BigDecimal("2.00"));
        OpcaoAposta oddInvalida = criarOpcao(11L, 21L, StatusEvento.ABERTO, agora.plusHours(2), new BigDecimal("1.00"));

        assertThatThrownBy(() -> validador.validarMultipla(apostador, null, new BigDecimal("10.00")))
                .isInstanceOf(DadoInvalidoException.class)
                .hasMessage("A aposta múltipla exige pelo menos duas seleções");

        assertThatThrownBy(() -> validador.validarMultipla(apostador, List.of(valida), new BigDecimal("10.00")))
                .isInstanceOf(DadoInvalidoException.class)
                .hasMessage("A aposta múltipla exige pelo menos duas seleções");

        assertThatThrownBy(() -> validador.validarMultipla(
                apostador, Arrays.asList(valida, null), new BigDecimal("10.00")))
                .isInstanceOf(DadoInvalidoException.class)
                .hasMessage("A odd da opção de aposta deve ser maior que 1,00");

        assertThatThrownBy(() -> validador.validarMultipla(
                apostador, List.of(valida, oddInvalida), new BigDecimal("10.00")))
                .isInstanceOf(DadoInvalidoException.class)
                .hasMessage("A odd da opção de aposta deve ser maior que 1,00");
    }

    @Test
    void deveBloquearOverflowNumericoDeOddCombinadaOuRetornoPotencialNaApostaMultipla() {
        Apostador apostador = criarApostador(new BigDecimal("1000.00"));
        // 5000.00 * 5000.00 * 500.00 = 12_500_000_000.00 > MAX_VALOR_DECIMAL_12_2 (9_999_999_999.99)
        OpcaoAposta op1 = criarOpcao(10L, 20L, StatusEvento.ABERTO, agora.plusHours(1), new BigDecimal("5000.00"));
        OpcaoAposta op2 = criarOpcao(11L, 21L, StatusEvento.ABERTO, agora.plusHours(2), new BigDecimal("5000.00"));
        OpcaoAposta op3 = criarOpcao(12L, 22L, StatusEvento.ABERTO, agora.plusHours(3), new BigDecimal("500.00"));

        assertThatThrownBy(() -> validador.validarMultipla(
                apostador, List.of(op1, op2, op3), new BigDecimal("10.00")))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessage("A odd combinada ou o retorno potencial excede o limite máximo permitido");

        // oddTotal = 5000.00 * 5000.00 = 25_000_000.00 (<= max), mas valor 500.00 -> retorno = 12_500_000_000.00 > max
        assertThatThrownBy(() -> validador.validarMultipla(
                apostador, List.of(op1, op2), new BigDecimal("500.00")))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessage("A odd combinada ou o retorno potencial excede o limite máximo permitido");

        // Valor menor mantendo retorno dentro de decimal(12,2): 100.00 * 25_000_000.00 = 2_500_000_000.00 <= max
        assertThatCode(() -> validador.validarMultipla(
                apostador, List.of(op1, op2), new BigDecimal("100.00")))
                .doesNotThrowAnyException();
    }

    @Test
    void deveRejeitarApostaMultiplaQuandoQualquerEventoEstiverFechadoOuIniciadoOuSaldoOuLimiteExcedido() {
        Apostador apostador = criarApostador(new BigDecimal("100.00"));
        apostador.setLimiteDiario(new BigDecimal("60.00"));
        OpcaoAposta aberta = criarOpcao(10L, 20L, StatusEvento.ABERTO, agora.plusHours(1), new BigDecimal("2.00"));
        OpcaoAposta encerrada = criarOpcao(11L, 21L, StatusEvento.ENCERRADO, agora.plusHours(2), new BigDecimal("2.00"));
        OpcaoAposta iniciada = criarOpcao(12L, 22L, StatusEvento.ABERTO, agora, new BigDecimal("2.00"));

        assertThatThrownBy(() -> validador.validarMultipla(
                apostador, List.of(aberta, encerrada), new BigDecimal("10.00")))
                .isInstanceOf(EventoNaoAbertoException.class)
                .hasMessage("Não é possível apostar em um evento que não está aberto");

        assertThatThrownBy(() -> validador.validarMultipla(
                apostador, List.of(aberta, iniciada), new BigDecimal("10.00")))
                .isInstanceOf(EventoNaoAbertoException.class)
                .hasMessage("Não é possível apostar em um evento que já iniciou");

        OpcaoAposta aberta2 = criarOpcao(13L, 23L, StatusEvento.ABERTO, agora.plusHours(2), new BigDecimal("1.90"));
        assertThatThrownBy(() -> validador.validarMultipla(
                apostador, List.of(aberta, aberta2), new BigDecimal("150.00")))
                .isInstanceOf(SaldoInsuficienteException.class)
                .hasMessage("Saldo insuficiente para realizar a aposta");

        LocalDateTime inicioDia = LocalDate.of(2026, 12, 17).atStartOfDay();
        LocalDateTime fimExclusivo = LocalDate.of(2026, 12, 18).atStartOfDay();
        when(apostaRepository.somarValorApostadoNoPeriodo(1L, inicioDia, fimExclusivo))
                .thenReturn(new BigDecimal("20.00"));

        assertThatThrownBy(() -> validador.validarMultipla(
                apostador, List.of(aberta, aberta2), new BigDecimal("50.00")))
                .isInstanceOf(LimiteDiarioExcedidoException.class)
                .hasMessage("Limite diário de apostas excedido");
    }

    private static Stream<BigDecimal> oddsInvalidas() {
        return Stream.of(
                null,
                new BigDecimal("1.00"),
                new BigDecimal("0.99"),
                new BigDecimal("0.00"),
                new BigDecimal("-1.50")
        );
    }

    private Apostador criarApostador(BigDecimal saldo) {
        Apostador apostador = new Apostador("Apostador Teste", "apostador@cassino.com", LocalDate.of(1995, 4, 10), saldo);
        apostador.setId(1L);
        apostador.setSaldo(saldo);
        return apostador;
    }

    private OpcaoAposta criarOpcao(StatusEvento status, LocalDateTime inicio, BigDecimal odd) {
        return criarOpcao(10L, 20L, status, inicio, odd);
    }

    private OpcaoAposta criarOpcao(
            Long eventoId,
            Long opcaoId,
            StatusEvento status,
            LocalDateTime inicio,
            BigDecimal odd) {
        Evento evento = new Evento("Bahia x Vitória", "Futebol", inicio, status);
        evento.setId(eventoId);
        OpcaoAposta opcao = new OpcaoAposta(evento, "Vitória Bahia", odd);
        opcao.setId(opcaoId);
        return opcao;
    }
}
