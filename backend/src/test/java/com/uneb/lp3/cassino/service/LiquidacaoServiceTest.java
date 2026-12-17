package com.uneb.lp3.cassino.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.uneb.lp3.cassino.dto.CancelamentoResumoResponseDTO;
import com.uneb.lp3.cassino.dto.LiquidacaoResumoResponseDTO;
import com.uneb.lp3.cassino.enums.StatusAposta;
import com.uneb.lp3.cassino.enums.StatusEvento;
import com.uneb.lp3.cassino.enums.TipoTransacao;
import com.uneb.lp3.cassino.exception.DadoInvalidoException;
import com.uneb.lp3.cassino.exception.EventoNaoAbertoException;
import com.uneb.lp3.cassino.exception.RegistroNaoEncontradoException;
import com.uneb.lp3.cassino.exception.RegraNegocioException;
import com.uneb.lp3.cassino.model.Aposta;
import com.uneb.lp3.cassino.model.ApostaSelecao;
import com.uneb.lp3.cassino.model.Apostador;
import com.uneb.lp3.cassino.model.Evento;
import com.uneb.lp3.cassino.model.OpcaoAposta;
import com.uneb.lp3.cassino.model.Transacao;
import com.uneb.lp3.cassino.repository.ApostaRepository;
import com.uneb.lp3.cassino.repository.ApostaSelecaoRepository;
import com.uneb.lp3.cassino.repository.EventoRepository;
import com.uneb.lp3.cassino.repository.OpcaoApostaRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class LiquidacaoServiceTest {

    @Mock
    private EventoRepository eventoRepository;

    @Mock
    private OpcaoApostaRepository opcaoApostaRepository;

    @Mock
    private ApostaRepository apostaRepository;

    @Mock
    private ApostaSelecaoRepository apostaSelecaoRepository;

    @Mock
    private CarteiraService carteiraService;

    private LiquidacaoService liquidacaoService;

    @BeforeEach
    void configurar() {
        liquidacaoService = new LiquidacaoService(
                eventoRepository,
                opcaoApostaRepository,
                apostaRepository,
                apostaSelecaoRepository,
                carteiraService
        );
    }

    @Test
    void deveEncerrarEventoLiquidandoApostasGanhasComArredondamentoHalfUpEPerdidas() {
        Evento evento = criarEvento(10L, StatusEvento.ABERTO);
        OpcaoAposta opcaoVencedora = criarOpcao(20L, evento, "Vitória Casa", new BigDecimal("2.55"));
        OpcaoAposta opcaoPerdedora = criarOpcao(21L, evento, "Empate", new BigDecimal("3.10"));

        Apostador apostador1 = criarApostador(1L, "João", new BigDecimal("100.00"));
        Apostador apostador2 = criarApostador(2L, "Maria", new BigDecimal("50.00"));
        Apostador apostador3 = criarApostador(3L, "Pedro", new BigDecimal("80.00"));

        // 10.01 * 2.55 = 25.5255 -> HALF_UP => 25.53
        Aposta apostaGanha1 = criarAposta(101L, apostador1, opcaoVencedora, new BigDecimal("10.01"), new BigDecimal("2.55"), StatusAposta.PENDENTE);
        // 20.00 * 1.85 = 37.00 (odd registrada preservada mesmo se opção tiver odd diferente)
        Aposta apostaGanha2 = criarAposta(102L, apostador2, opcaoVencedora, new BigDecimal("20.00"), new BigDecimal("1.85"), StatusAposta.PENDENTE);
        Aposta apostaPerdida = criarAposta(103L, apostador3, opcaoPerdedora, new BigDecimal("15.00"), new BigDecimal("3.10"), StatusAposta.PENDENTE);

        when(eventoRepository.buscarPorIdComBloqueio(10L)).thenReturn(Optional.of(evento));
        when(opcaoApostaRepository.findById(20L)).thenReturn(Optional.of(opcaoVencedora));
        when(apostaRepository.buscarPorEventoEStatus(10L, StatusAposta.PENDENTE))
                .thenReturn(List.of(apostaGanha1, apostaGanha2, apostaPerdida));
        when(carteiraService.registrarTransacao(any(Apostador.class), eq(TipoTransacao.PREMIO), any(BigDecimal.class), anyLong()))
                .thenAnswer(inv -> new Transacao(
                        inv.getArgument(0),
                        inv.getArgument(3),
                        TipoTransacao.PREMIO,
                        inv.getArgument(2),
                        new BigDecimal("200.00"),
                        LocalDateTime.now()));

        LiquidacaoResumoResponseDTO resumo = liquidacaoService.encerrar(10L, 20L);

        assertThat(resumo.eventoId()).isEqualTo(10L);
        assertThat(resumo.statusEvento()).isEqualTo(StatusEvento.ENCERRADO);
        assertThat(resumo.opcaoVencedoraId()).isEqualTo(20L);
        assertThat(resumo.ganhas()).isEqualTo(2L);
        assertThat(resumo.perdidas()).isEqualTo(1L);
        assertThat(resumo.totalPago()).isEqualByComparingTo("62.53");
        assertThat(resumo.totalPago().scale()).isEqualTo(2);

        assertThat(apostaGanha1.getStatus()).isEqualTo(StatusAposta.GANHA);
        assertThat(apostaGanha1.getPremio()).isEqualByComparingTo("25.53");
        assertThat(apostaGanha1.getPremio().scale()).isEqualTo(2);

        assertThat(apostaGanha2.getStatus()).isEqualTo(StatusAposta.GANHA);
        assertThat(apostaGanha2.getPremio()).isEqualByComparingTo("37.00");

        assertThat(apostaPerdida.getStatus()).isEqualTo(StatusAposta.PERDIDA);
        assertThat(apostaPerdida.getPremio()).isNull();

        assertThat(evento.getStatus()).isEqualTo(StatusEvento.ENCERRADO);

        InOrder ordem = inOrder(eventoRepository, apostaRepository, carteiraService);
        ordem.verify(eventoRepository).buscarPorIdComBloqueio(10L);
        ordem.verify(apostaRepository).buscarPorEventoEStatus(10L, StatusAposta.PENDENTE);
        ordem.verify(apostaRepository).save(apostaGanha1);
        ordem.verify(carteiraService).registrarTransacao(apostador1, TipoTransacao.PREMIO, new BigDecimal("25.53"), 101L);
        ordem.verify(apostaRepository).save(apostaGanha2);
        ordem.verify(carteiraService).registrarTransacao(apostador2, TipoTransacao.PREMIO, new BigDecimal("37.00"), 102L);
        ordem.verify(apostaRepository).save(apostaPerdida);
        ordem.verify(eventoRepository).save(evento);

        verify(carteiraService, never()).registrarTransacao(eq(apostador3), any(), any(), anyLong());
    }

    @Test
    void deveEncerrarEventoSemApostasPendentes() {
        Evento evento = criarEvento(10L, StatusEvento.ABERTO);
        OpcaoAposta opcaoVencedora = criarOpcao(20L, evento, "Vitória", new BigDecimal("2.00"));

        when(eventoRepository.buscarPorIdComBloqueio(10L)).thenReturn(Optional.of(evento));
        when(opcaoApostaRepository.findById(20L)).thenReturn(Optional.of(opcaoVencedora));
        when(apostaRepository.buscarPorEventoEStatus(10L, StatusAposta.PENDENTE)).thenReturn(List.of());

        LiquidacaoResumoResponseDTO resumo = liquidacaoService.encerrar(10L, 20L);

        assertThat(resumo.eventoId()).isEqualTo(10L);
        assertThat(resumo.statusEvento()).isEqualTo(StatusEvento.ENCERRADO);
        assertThat(resumo.opcaoVencedoraId()).isEqualTo(20L);
        assertThat(resumo.ganhas()).isZero();
        assertThat(resumo.perdidas()).isZero();
        assertThat(resumo.totalPago()).isEqualByComparingTo("0.00");
        assertThat(resumo.totalPago().scale()).isEqualTo(2);

        assertThat(evento.getStatus()).isEqualTo(StatusEvento.ENCERRADO);
        verify(eventoRepository).save(evento);
        verify(apostaRepository, never()).save(any());
        verify(carteiraService, never()).registrarTransacao(any(Apostador.class), any(), any(), any());
    }

    @Test
    void deveIgnorarApostasNaoPendentesDuranteEncerramentoECancelamento() {
        Evento evento = criarEvento(10L, StatusEvento.ABERTO);
        OpcaoAposta opcao = criarOpcao(20L, evento, "Vitória", new BigDecimal("2.00"));
        Apostador apostador = criarApostador(1L, "João", new BigDecimal("100.00"));
        Aposta apostaJaGanha = criarAposta(101L, apostador, opcao, new BigDecimal("10.00"), new BigDecimal("2.00"), StatusAposta.GANHA);
        apostaJaGanha.setPremio(new BigDecimal("20.00"));

        when(eventoRepository.buscarPorIdComBloqueio(10L)).thenReturn(Optional.of(evento));
        when(opcaoApostaRepository.findById(20L)).thenReturn(Optional.of(opcao));
        when(apostaRepository.buscarPorEventoEStatus(10L, StatusAposta.PENDENTE)).thenReturn(List.of(apostaJaGanha));

        LiquidacaoResumoResponseDTO resumoEncerramento = liquidacaoService.encerrar(10L, 20L);

        assertThat(resumoEncerramento.ganhas()).isZero();
        assertThat(resumoEncerramento.perdidas()).isZero();
        assertThat(resumoEncerramento.totalPago()).isEqualByComparingTo("0.00");
        assertThat(apostaJaGanha.getStatus()).isEqualTo(StatusAposta.GANHA);
        assertThat(apostaJaGanha.getPremio()).isEqualByComparingTo("20.00");

        Evento eventoCancelamento = criarEvento(11L, StatusEvento.ABERTO);
        OpcaoAposta opcaoCancelamento = criarOpcao(21L, eventoCancelamento, "Vitória", new BigDecimal("2.00"));
        Aposta apostaJaAnulada = criarAposta(102L, apostador, opcaoCancelamento, new BigDecimal("15.00"), new BigDecimal("2.00"), StatusAposta.ANULADA);

        when(eventoRepository.buscarPorIdComBloqueio(11L)).thenReturn(Optional.of(eventoCancelamento));
        when(apostaRepository.buscarPorEventoEStatus(11L, StatusAposta.PENDENTE)).thenReturn(List.of(apostaJaAnulada));

        CancelamentoResumoResponseDTO resumoCancelamento = liquidacaoService.cancelar(11L);

        assertThat(resumoCancelamento.anuladas()).isZero();
        assertThat(resumoCancelamento.totalEstornado()).isEqualByComparingTo("0.00");
        verify(apostaRepository, never()).save(any());
        verify(carteiraService, never()).registrarTransacao(any(Apostador.class), any(), any(), any());
    }

    @Test
    void deveCancelarEventoEstornandoApostasPendentes() {
        Evento evento = criarEvento(10L, StatusEvento.ABERTO);
        OpcaoAposta opcao1 = criarOpcao(20L, evento, "Vitória", new BigDecimal("2.00"));
        OpcaoAposta opcao2 = criarOpcao(21L, evento, "Empate", new BigDecimal("3.20"));

        Apostador apostador1 = criarApostador(1L, "João", new BigDecimal("70.00"));
        Apostador apostador2 = criarApostador(2L, "Maria", new BigDecimal("25.00"));

        Aposta aposta1 = criarAposta(101L, apostador1, opcao1, new BigDecimal("30.00"), new BigDecimal("2.00"), StatusAposta.PENDENTE);
        Aposta aposta2 = criarAposta(102L, apostador2, opcao2, new BigDecimal("45.50"), new BigDecimal("3.20"), StatusAposta.PENDENTE);

        when(eventoRepository.buscarPorIdComBloqueio(10L)).thenReturn(Optional.of(evento));
        when(apostaRepository.buscarPorEventoEStatus(10L, StatusAposta.PENDENTE)).thenReturn(List.of(aposta1, aposta2));
        when(carteiraService.registrarTransacao(any(Apostador.class), eq(TipoTransacao.ESTORNO), any(BigDecimal.class), anyLong()))
                .thenAnswer(inv -> new Transacao(
                        inv.getArgument(0),
                        inv.getArgument(3),
                        TipoTransacao.ESTORNO,
                        inv.getArgument(2),
                        new BigDecimal("100.00"),
                        LocalDateTime.now()));

        CancelamentoResumoResponseDTO resumo = liquidacaoService.cancelar(10L);

        assertThat(resumo.eventoId()).isEqualTo(10L);
        assertThat(resumo.statusEvento()).isEqualTo(StatusEvento.CANCELADO);
        assertThat(resumo.anuladas()).isEqualTo(2L);
        assertThat(resumo.totalEstornado()).isEqualByComparingTo("75.50");
        assertThat(resumo.totalEstornado().scale()).isEqualTo(2);

        assertThat(aposta1.getStatus()).isEqualTo(StatusAposta.ANULADA);
        assertThat(aposta1.getPremio()).isNull();
        assertThat(aposta2.getStatus()).isEqualTo(StatusAposta.ANULADA);
        assertThat(aposta2.getPremio()).isNull();
        assertThat(evento.getStatus()).isEqualTo(StatusEvento.CANCELADO);

        InOrder ordem = inOrder(eventoRepository, apostaRepository, carteiraService);
        ordem.verify(eventoRepository).buscarPorIdComBloqueio(10L);
        ordem.verify(apostaRepository).buscarPorEventoEStatus(10L, StatusAposta.PENDENTE);
        ordem.verify(apostaRepository).save(aposta1);
        ordem.verify(carteiraService).registrarTransacao(apostador1, TipoTransacao.ESTORNO, new BigDecimal("30.00"), 101L);
        ordem.verify(apostaRepository).save(aposta2);
        ordem.verify(carteiraService).registrarTransacao(apostador2, TipoTransacao.ESTORNO, new BigDecimal("45.50"), 102L);
        ordem.verify(eventoRepository).save(evento);
    }

    @Test
    void deveCancelarEventoSemApostasPendentes() {
        Evento evento = criarEvento(10L, StatusEvento.ABERTO);

        when(eventoRepository.buscarPorIdComBloqueio(10L)).thenReturn(Optional.of(evento));
        when(apostaRepository.buscarPorEventoEStatus(10L, StatusAposta.PENDENTE)).thenReturn(List.of());

        CancelamentoResumoResponseDTO resumo = liquidacaoService.cancelar(10L);

        assertThat(resumo.eventoId()).isEqualTo(10L);
        assertThat(resumo.statusEvento()).isEqualTo(StatusEvento.CANCELADO);
        assertThat(resumo.anuladas()).isZero();
        assertThat(resumo.totalEstornado()).isEqualByComparingTo("0.00");
        assertThat(evento.getStatus()).isEqualTo(StatusEvento.CANCELADO);
        verify(eventoRepository).save(evento);
        verify(carteiraService, never()).registrarTransacao(any(Apostador.class), any(), any(), any());
    }

    @Test
    void deveLancarEventoNaoAbertoAoTentarDuplaLiquidacaoOuEncerrarCancelado() {
        Evento encerrado = criarEvento(10L, StatusEvento.ENCERRADO);
        when(eventoRepository.buscarPorIdComBloqueio(10L)).thenReturn(Optional.of(encerrado));

        assertThatThrownBy(() -> liquidacaoService.encerrar(10L, 20L))
                .isInstanceOf(EventoNaoAbertoException.class)
                .hasMessage("Evento já liquidado");

        Evento cancelado = criarEvento(11L, StatusEvento.CANCELADO);
        when(eventoRepository.buscarPorIdComBloqueio(11L)).thenReturn(Optional.of(cancelado));

        assertThatThrownBy(() -> liquidacaoService.encerrar(11L, 20L))
                .isInstanceOf(EventoNaoAbertoException.class)
                .hasMessage("Não é possível encerrar um evento cancelado");

        verify(opcaoApostaRepository, never()).findById(anyLong());
        verify(apostaRepository, never()).buscarPorEventoEStatus(anyLong(), any());
        verify(carteiraService, never()).registrarTransacao(any(Apostador.class), any(), any(), any());
    }

    @ParameterizedTest
    @EnumSource(value = StatusEvento.class, names = {"ENCERRADO", "CANCELADO"})
    void deveLancarEventoNaoAbertoAoCancelarEventoNaoAberto(StatusEvento statusInvalido) {
        Evento evento = criarEvento(10L, statusInvalido);
        when(eventoRepository.buscarPorIdComBloqueio(10L)).thenReturn(Optional.of(evento));

        assertThatThrownBy(() -> liquidacaoService.cancelar(10L))
                .isInstanceOf(EventoNaoAbertoException.class)
                .hasMessage("Apenas eventos com status ABERTO podem ser cancelados");

        verify(apostaRepository, never()).buscarPorEventoEStatus(anyLong(), any());
        verify(carteiraService, never()).registrarTransacao(any(Apostador.class), any(), any(), any());
    }

    @Test
    void deveLancarRegraNegocioQuandoOpcaoVencedoraPertencerAOutroEvento() {
        Evento eventoAlvo = criarEvento(10L, StatusEvento.ABERTO);
        Evento outroEvento = criarEvento(99L, StatusEvento.ABERTO);
        OpcaoAposta opcaoDeOutroEvento = criarOpcao(30L, outroEvento, "Vitória Visitante", new BigDecimal("2.10"));

        when(eventoRepository.buscarPorIdComBloqueio(10L)).thenReturn(Optional.of(eventoAlvo));
        when(opcaoApostaRepository.findById(30L)).thenReturn(Optional.of(opcaoDeOutroEvento));

        assertThatThrownBy(() -> liquidacaoService.encerrar(10L, 30L))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessage("A opção vencedora informada não pertence a este evento");

        assertThat(eventoAlvo.getStatus()).isEqualTo(StatusEvento.ABERTO);
        verify(apostaRepository, never()).buscarPorEventoEStatus(anyLong(), any());
        verify(eventoRepository, never()).save(any());
        verify(carteiraService, never()).registrarTransacao(any(Apostador.class), any(), any(), any());
    }

    @Test
    void deveLancarRegistroNaoEncontradoQuandoEventoOuOpcaoNaoExistirem() {
        when(eventoRepository.buscarPorIdComBloqueio(404L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> liquidacaoService.encerrar(404L, 20L))
                .isInstanceOf(RegistroNaoEncontradoException.class)
                .hasMessage("Registro não encontrado com o id: 404");

        assertThatThrownBy(() -> liquidacaoService.cancelar(404L))
                .isInstanceOf(RegistroNaoEncontradoException.class)
                .hasMessage("Registro não encontrado com o id: 404");

        Evento evento = criarEvento(10L, StatusEvento.ABERTO);
        when(eventoRepository.buscarPorIdComBloqueio(10L)).thenReturn(Optional.of(evento));
        when(opcaoApostaRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> liquidacaoService.encerrar(10L, 999L))
                .isInstanceOf(RegistroNaoEncontradoException.class)
                .hasMessage("Registro não encontrado com o id: 999");

        verify(apostaRepository, never()).buscarPorEventoEStatus(anyLong(), any());
        verify(carteiraService, never()).registrarTransacao(any(Apostador.class), any(), any(), any());
    }

    @Test
    void deveLancarDadoInvalidoQuandoParametrosForemNulos() {
        assertThatThrownBy(() -> liquidacaoService.encerrar(null, 20L))
                .isInstanceOf(DadoInvalidoException.class)
                .hasMessage("O identificador do evento é obrigatório");

        assertThatThrownBy(() -> liquidacaoService.encerrar(10L, null))
                .isInstanceOf(DadoInvalidoException.class)
                .hasMessage("A opção vencedora é obrigatória");

        assertThatThrownBy(() -> liquidacaoService.cancelar(null))
                .isInstanceOf(DadoInvalidoException.class)
                .hasMessage("O identificador do evento é obrigatório");

        verify(eventoRepository, never()).buscarPorIdComBloqueio(anyLong());
    }

    @Test
    void devePropagarExcecaoEmFalhaNoMeioDaLiquidacaoParaGarantirRollback() {
        Evento evento = criarEvento(10L, StatusEvento.ABERTO);
        OpcaoAposta opcao = criarOpcao(20L, evento, "Vitória", new BigDecimal("2.00"));
        Apostador apostador1 = criarApostador(1L, "João", new BigDecimal("100.00"));
        Apostador apostador2 = criarApostador(2L, "Maria", new BigDecimal("100.00"));

        Aposta aposta1 = criarAposta(101L, apostador1, opcao, new BigDecimal("10.00"), new BigDecimal("2.00"), StatusAposta.PENDENTE);
        Aposta aposta2 = criarAposta(102L, apostador2, opcao, new BigDecimal("20.00"), new BigDecimal("2.00"), StatusAposta.PENDENTE);

        when(eventoRepository.buscarPorIdComBloqueio(10L)).thenReturn(Optional.of(evento));
        when(opcaoApostaRepository.findById(20L)).thenReturn(Optional.of(opcao));
        when(apostaRepository.buscarPorEventoEStatus(10L, StatusAposta.PENDENTE)).thenReturn(List.of(aposta1, aposta2));
        when(carteiraService.registrarTransacao(apostador1, TipoTransacao.PREMIO, new BigDecimal("20.00"), 101L))
                .thenReturn(new Transacao(apostador1, 101L, TipoTransacao.PREMIO, new BigDecimal("20.00"), new BigDecimal("120.00"), LocalDateTime.now()));
        doThrow(new IllegalStateException("Falha simulada na carteira"))
                .when(carteiraService)
                .registrarTransacao(apostador2, TipoTransacao.PREMIO, new BigDecimal("40.00"), 102L);

        assertThatThrownBy(() -> liquidacaoService.encerrar(10L, 20L))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Falha simulada na carteira");

        verify(eventoRepository, never()).save(any());
    }

    @Test
    void devePropagarExcecaoEmFalhaNoMeioDoCancelamentoParaGarantirRollback() {
        Evento evento = criarEvento(10L, StatusEvento.ABERTO);
        OpcaoAposta opcao = criarOpcao(20L, evento, "Vitória", new BigDecimal("2.00"));
        Apostador apostador1 = criarApostador(1L, "João", new BigDecimal("100.00"));
        Apostador apostador2 = criarApostador(2L, "Maria", new BigDecimal("100.00"));

        Aposta aposta1 = criarAposta(101L, apostador1, opcao, new BigDecimal("10.00"), new BigDecimal("2.00"), StatusAposta.PENDENTE);
        Aposta aposta2 = criarAposta(102L, apostador2, opcao, new BigDecimal("20.00"), new BigDecimal("2.00"), StatusAposta.PENDENTE);

        when(eventoRepository.buscarPorIdComBloqueio(10L)).thenReturn(Optional.of(evento));
        when(apostaRepository.buscarPorEventoEStatus(10L, StatusAposta.PENDENTE)).thenReturn(List.of(aposta1, aposta2));
        when(carteiraService.registrarTransacao(apostador1, TipoTransacao.ESTORNO, new BigDecimal("10.00"), 101L))
                .thenReturn(new Transacao(apostador1, 101L, TipoTransacao.ESTORNO, new BigDecimal("10.00"), new BigDecimal("110.00"), LocalDateTime.now()));
        doThrow(new IllegalStateException("Falha simulada no estorno"))
                .when(carteiraService)
                .registrarTransacao(apostador2, TipoTransacao.ESTORNO, new BigDecimal("20.00"), 102L);

        assertThatThrownBy(() -> liquidacaoService.cancelar(10L))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Falha simulada no estorno");

        verify(eventoRepository, never()).save(any());
    }

    @Test
    void deveManterApostaMultiplaPendenteAteUltimaSelecaoVencerELiquidarComBloqueioEmOrdemCrescente() {
        Evento evento1 = criarEvento(10L, StatusEvento.ABERTO);
        Evento evento2 = criarEvento(11L, StatusEvento.ABERTO);
        OpcaoAposta op1 = criarOpcao(20L, evento1, "Vitória Casa", new BigDecimal("2.00"));
        OpcaoAposta op2 = criarOpcao(21L, evento2, "Vitória Visitante", new BigDecimal("1.90"));
        Apostador apostador = criarApostador(1L, "João", new BigDecimal("100.00"));

        // oddTotal = 3.80; valor = 10.00; premio esperado = 38.00
        Aposta multipla = criarAposta(200L, apostador, null, new BigDecimal("10.00"), new BigDecimal("3.80"), StatusAposta.PENDENTE);
        ApostaSelecao sel1 = new ApostaSelecao(multipla, op1, new BigDecimal("2.00"), StatusAposta.PENDENTE);
        sel1.setId(1L);
        ApostaSelecao sel2 = new ApostaSelecao(multipla, op2, new BigDecimal("1.90"), StatusAposta.PENDENTE);
        sel2.setId(2L);
        multipla.adicionarSelecao(sel1);
        multipla.adicionarSelecao(sel2);

        // Encerramento do Evento 1: sel1 ganha, mas sel2 continua PENDENTE
        when(eventoRepository.buscarPorIdComBloqueio(10L)).thenReturn(Optional.of(evento1));
        when(opcaoApostaRepository.findById(20L)).thenReturn(Optional.of(op1));
        when(apostaRepository.buscarPorEventoEStatus(10L, StatusAposta.PENDENTE)).thenReturn(List.of());
        when(apostaSelecaoRepository.buscarPorEventoEStatus(10L, StatusAposta.PENDENTE)).thenReturn(List.of(sel1));
        when(apostaRepository.buscarPorIdsComBloqueio(List.of(200L))).thenReturn(List.of(multipla));

        LiquidacaoResumoResponseDTO resumo1 = liquidacaoService.encerrar(10L, 20L);

        assertThat(resumo1.ganhas()).isZero();
        assertThat(resumo1.perdidas()).isZero();
        assertThat(resumo1.totalPago()).isEqualByComparingTo("0.00");
        assertThat(sel1.getStatus()).isEqualTo(StatusAposta.GANHA);
        assertThat(multipla.getStatus()).isEqualTo(StatusAposta.PENDENTE);
        assertThat(multipla.getPremio()).isNull();
        verify(carteiraService, never()).registrarTransacao(any(Apostador.class), any(), any(), any());

        // Encerramento do Evento 2: sel2 ganha e todas as seleções ativas estão GANHA
        when(eventoRepository.buscarPorIdComBloqueio(11L)).thenReturn(Optional.of(evento2));
        when(opcaoApostaRepository.findById(21L)).thenReturn(Optional.of(op2));
        when(apostaRepository.buscarPorEventoEStatus(11L, StatusAposta.PENDENTE)).thenReturn(List.of());
        when(apostaSelecaoRepository.buscarPorEventoEStatus(11L, StatusAposta.PENDENTE)).thenReturn(List.of(sel2));
        when(apostaRepository.buscarPorIdsComBloqueio(List.of(200L))).thenReturn(List.of(multipla));
        when(carteiraService.registrarTransacao(apostador, TipoTransacao.PREMIO, new BigDecimal("38.00"), 200L))
                .thenReturn(new Transacao(apostador, 200L, TipoTransacao.PREMIO, new BigDecimal("38.00"), new BigDecimal("138.00"), LocalDateTime.now()));

        LiquidacaoResumoResponseDTO resumo2 = liquidacaoService.encerrar(11L, 21L);

        assertThat(resumo2.ganhas()).isEqualTo(1L);
        assertThat(resumo2.perdidas()).isZero();
        assertThat(resumo2.totalPago()).isEqualByComparingTo("38.00");
        assertThat(sel2.getStatus()).isEqualTo(StatusAposta.GANHA);
        assertThat(multipla.getStatus()).isEqualTo(StatusAposta.GANHA);
        assertThat(multipla.getPremio()).isEqualByComparingTo("38.00");

        InOrder ordem = inOrder(eventoRepository, apostaSelecaoRepository, apostaRepository, carteiraService);
        ordem.verify(eventoRepository).buscarPorIdComBloqueio(11L);
        ordem.verify(apostaSelecaoRepository).buscarPorEventoEStatus(11L, StatusAposta.PENDENTE);
        ordem.verify(apostaRepository).buscarPorIdsComBloqueio(List.of(200L));
        ordem.verify(apostaRepository).save(multipla);
        ordem.verify(carteiraService).registrarTransacao(apostador, TipoTransacao.PREMIO, new BigDecimal("38.00"), 200L);
    }

    @Test
    void deveMarcarMultiplaComoPerdidaNaPrimeiraSelecaoPerdidaENaoReliquidarNosDemaisEventos() {
        Evento evento1 = criarEvento(10L, StatusEvento.ABERTO);
        Evento evento2 = criarEvento(11L, StatusEvento.ABERTO);
        OpcaoAposta op1 = criarOpcao(20L, evento1, "Vitória Casa", new BigDecimal("2.00"));
        OpcaoAposta op1Vencedora = criarOpcao(29L, evento1, "Empate", new BigDecimal("3.00"));
        OpcaoAposta op2 = criarOpcao(21L, evento2, "Vitória Visitante", new BigDecimal("1.90"));
        Apostador apostador = criarApostador(1L, "João", new BigDecimal("100.00"));

        Aposta multipla = criarAposta(200L, apostador, null, new BigDecimal("10.00"), new BigDecimal("3.80"), StatusAposta.PENDENTE);
        ApostaSelecao sel1 = new ApostaSelecao(multipla, op1, new BigDecimal("2.00"), StatusAposta.PENDENTE);
        sel1.setId(1L);
        ApostaSelecao sel2 = new ApostaSelecao(multipla, op2, new BigDecimal("1.90"), StatusAposta.PENDENTE);
        sel2.setId(2L);
        multipla.adicionarSelecao(sel1);
        multipla.adicionarSelecao(sel2);

        when(eventoRepository.buscarPorIdComBloqueio(10L)).thenReturn(Optional.of(evento1));
        when(opcaoApostaRepository.findById(29L)).thenReturn(Optional.of(op1Vencedora));
        when(apostaRepository.buscarPorEventoEStatus(10L, StatusAposta.PENDENTE)).thenReturn(List.of());
        when(apostaSelecaoRepository.buscarPorEventoEStatus(10L, StatusAposta.PENDENTE)).thenReturn(List.of(sel1));
        when(apostaRepository.buscarPorIdsComBloqueio(List.of(200L))).thenReturn(List.of(multipla));

        LiquidacaoResumoResponseDTO resumo1 = liquidacaoService.encerrar(10L, 29L);
        assertThat(resumo1.perdidas()).isEqualTo(1L);
        assertThat(sel1.getStatus()).isEqualTo(StatusAposta.PERDIDA);
        assertThat(multipla.getStatus()).isEqualTo(StatusAposta.PERDIDA);

        // Quando o Evento 2 encerra depois, sel2 atualiza para GANHA mas a aposta continua PERDIDA sem incrementar contadores
        when(eventoRepository.buscarPorIdComBloqueio(11L)).thenReturn(Optional.of(evento2));
        when(opcaoApostaRepository.findById(21L)).thenReturn(Optional.of(op2));
        when(apostaRepository.buscarPorEventoEStatus(11L, StatusAposta.PENDENTE)).thenReturn(List.of());
        when(apostaSelecaoRepository.buscarPorEventoEStatus(11L, StatusAposta.PENDENTE)).thenReturn(List.of(sel2));
        when(apostaRepository.buscarPorIdsComBloqueio(List.of(200L))).thenReturn(List.of(multipla));

        LiquidacaoResumoResponseDTO resumo2 = liquidacaoService.encerrar(11L, 21L);
        assertThat(resumo2.ganhas()).isZero();
        assertThat(resumo2.perdidas()).isZero();
        assertThat(resumo2.totalPago()).isEqualByComparingTo("0.00");
        assertThat(sel2.getStatus()).isEqualTo(StatusAposta.GANHA);
        assertThat(multipla.getStatus()).isEqualTo(StatusAposta.PERDIDA);
        verify(carteiraService, never()).registrarTransacao(any(Apostador.class), any(), any(), any());
    }

    @Test
    void deveAnularApenasSelecaoDoEventoCanceladoRecalcularOddEEstornarSomenteSeTodasAnuladas() {
        Evento evento1 = criarEvento(10L, StatusEvento.ABERTO);
        Evento evento2 = criarEvento(11L, StatusEvento.ABERTO);
        OpcaoAposta op1 = criarOpcao(20L, evento1, "Vitória Casa", new BigDecimal("2.10"));
        OpcaoAposta op2 = criarOpcao(21L, evento2, "Vitória Visitante", new BigDecimal("1.85"));
        Apostador apostador = criarApostador(1L, "Maria", new BigDecimal("50.00"));

        Aposta multipla = criarAposta(200L, apostador, null, new BigDecimal("20.00"), new BigDecimal("3.89"), StatusAposta.PENDENTE);
        ApostaSelecao sel1 = new ApostaSelecao(multipla, op1, new BigDecimal("2.10"), StatusAposta.PENDENTE);
        sel1.setId(1L);
        ApostaSelecao sel2 = new ApostaSelecao(multipla, op2, new BigDecimal("1.85"), StatusAposta.PENDENTE);
        sel2.setId(2L);
        multipla.adicionarSelecao(sel1);
        multipla.adicionarSelecao(sel2);

        // Cancelamento do Evento 1: anula apenas sel1 e recalcula odd para 1.85
        when(eventoRepository.buscarPorIdComBloqueio(10L)).thenReturn(Optional.of(evento1));
        when(apostaRepository.buscarPorEventoEStatus(10L, StatusAposta.PENDENTE)).thenReturn(List.of());
        when(apostaSelecaoRepository.buscarPorEventoEStatus(10L, StatusAposta.PENDENTE)).thenReturn(List.of(sel1));
        when(apostaRepository.buscarPorIdsComBloqueio(List.of(200L))).thenReturn(List.of(multipla));

        CancelamentoResumoResponseDTO resumo1 = liquidacaoService.cancelar(10L);
        assertThat(resumo1.anuladas()).isZero();
        assertThat(resumo1.totalEstornado()).isEqualByComparingTo("0.00");
        assertThat(sel1.getStatus()).isEqualTo(StatusAposta.ANULADA);
        assertThat(sel2.getStatus()).isEqualTo(StatusAposta.PENDENTE);
        assertThat(multipla.getStatus()).isEqualTo(StatusAposta.PENDENTE);
        assertThat(multipla.getOddRegistrada()).isEqualByComparingTo("1.85");
        verify(carteiraService, never()).registrarTransacao(any(Apostador.class), any(), any(), any());

        // Cancelamento do Evento 2: todas as seleções anuladas -> estorno integral
        when(eventoRepository.buscarPorIdComBloqueio(11L)).thenReturn(Optional.of(evento2));
        when(apostaRepository.buscarPorEventoEStatus(11L, StatusAposta.PENDENTE)).thenReturn(List.of());
        when(apostaSelecaoRepository.buscarPorEventoEStatus(11L, StatusAposta.PENDENTE)).thenReturn(List.of(sel2));
        when(apostaRepository.buscarPorIdsComBloqueio(List.of(200L))).thenReturn(List.of(multipla));
        when(carteiraService.registrarTransacao(apostador, TipoTransacao.ESTORNO, new BigDecimal("20.00"), 200L))
                .thenReturn(new Transacao(apostador, 200L, TipoTransacao.ESTORNO, new BigDecimal("20.00"), new BigDecimal("70.00"), LocalDateTime.now()));

        CancelamentoResumoResponseDTO resumo2 = liquidacaoService.cancelar(11L);
        assertThat(resumo2.anuladas()).isEqualTo(1L);
        assertThat(resumo2.totalEstornado()).isEqualByComparingTo("20.00");
        assertThat(sel2.getStatus()).isEqualTo(StatusAposta.ANULADA);
        assertThat(multipla.getStatus()).isEqualTo(StatusAposta.ANULADA);
        assertThat(multipla.getPremio()).isNull();
    }

    @Test
    void deveLiquidarMultiplaComoGanhaQuandoUnicaSelecaoRestanteAposCancelamentoJaEstiverGanha() {
        Evento evento1 = criarEvento(10L, StatusEvento.ENCERRADO);
        Evento evento2 = criarEvento(11L, StatusEvento.ABERTO);
        OpcaoAposta op1 = criarOpcao(20L, evento1, "Vitória Casa", new BigDecimal("2.10"));
        OpcaoAposta op2 = criarOpcao(21L, evento2, "Vitória Visitante", new BigDecimal("1.85"));
        Apostador apostador = criarApostador(1L, "Carlos", new BigDecimal("50.00"));

        Aposta multipla = criarAposta(200L, apostador, null, new BigDecimal("10.00"), new BigDecimal("3.89"), StatusAposta.PENDENTE);
        ApostaSelecao sel1 = new ApostaSelecao(multipla, op1, new BigDecimal("2.10"), StatusAposta.GANHA);
        sel1.setId(1L);
        ApostaSelecao sel2 = new ApostaSelecao(multipla, op2, new BigDecimal("1.85"), StatusAposta.PENDENTE);
        sel2.setId(2L);
        multipla.adicionarSelecao(sel1);
        multipla.adicionarSelecao(sel2);

        when(eventoRepository.buscarPorIdComBloqueio(11L)).thenReturn(Optional.of(evento2));
        when(apostaRepository.buscarPorEventoEStatus(11L, StatusAposta.PENDENTE)).thenReturn(List.of());
        when(apostaSelecaoRepository.buscarPorEventoEStatus(11L, StatusAposta.PENDENTE)).thenReturn(List.of(sel2));
        when(apostaRepository.buscarPorIdsComBloqueio(List.of(200L))).thenReturn(List.of(multipla));
        when(carteiraService.registrarTransacao(apostador, TipoTransacao.PREMIO, new BigDecimal("21.00"), 200L))
                .thenReturn(new Transacao(apostador, 200L, TipoTransacao.PREMIO, new BigDecimal("21.00"), new BigDecimal("71.00"), LocalDateTime.now()));

        CancelamentoResumoResponseDTO resumo = liquidacaoService.cancelar(11L);

        assertThat(resumo.anuladas()).isZero();
        assertThat(resumo.totalEstornado()).isEqualByComparingTo("0.00");
        assertThat(sel2.getStatus()).isEqualTo(StatusAposta.ANULADA);
        assertThat(multipla.getOddRegistrada()).isEqualByComparingTo("2.10");
        assertThat(multipla.getStatus()).isEqualTo(StatusAposta.GANHA);
        assertThat(multipla.getPremio()).isEqualByComparingTo("21.00");
        verify(carteiraService).registrarTransacao(apostador, TipoTransacao.PREMIO, new BigDecimal("21.00"), 200L);
    }

    private Evento criarEvento(Long id, StatusEvento status) {
        Evento evento = new Evento("Bahia x Vitória", "Futebol", LocalDateTime.of(2026, 12, 30, 20, 0), status);
        evento.setId(id);
        return evento;
    }

    private OpcaoAposta criarOpcao(Long id, Evento evento, String descricao, BigDecimal odd) {
        OpcaoAposta opcao = new OpcaoAposta(evento, descricao, odd);
        opcao.setId(id);
        return opcao;
    }

    private Apostador criarApostador(Long id, String nome, BigDecimal saldo) {
        Apostador apostador = new Apostador(nome, nome.toLowerCase() + "@cassino.com", LocalDate.of(1995, 5, 15), saldo);
        apostador.setId(id);
        apostador.setVersao(0L);
        return apostador;
    }

    private Aposta criarAposta(
            Long id,
            Apostador apostador,
            OpcaoAposta opcao,
            BigDecimal valor,
            BigDecimal oddRegistrada,
            StatusAposta status) {
        Aposta aposta = new Aposta(apostador, opcao, valor, oddRegistrada, null, status, LocalDateTime.of(2026, 12, 17, 15, 0));
        aposta.setId(id);
        return aposta;
    }
}
