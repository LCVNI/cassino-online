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

import com.uneb.lp3.cassino.dto.ApostaRequestDTO;
import com.uneb.lp3.cassino.dto.ApostaResponseDTO;
import com.uneb.lp3.cassino.dto.PageDTO;
import com.uneb.lp3.cassino.dto.mapper.ApostaMapper;
import com.uneb.lp3.cassino.enums.StatusAposta;
import com.uneb.lp3.cassino.enums.StatusEvento;
import com.uneb.lp3.cassino.enums.TipoTransacao;
import com.uneb.lp3.cassino.exception.DadoInvalidoException;
import com.uneb.lp3.cassino.exception.EventoNaoAbertoException;
import com.uneb.lp3.cassino.exception.RegistroNaoEncontradoException;
import com.uneb.lp3.cassino.exception.RegraNegocioException;
import com.uneb.lp3.cassino.exception.SaldoInsuficienteException;
import com.uneb.lp3.cassino.model.Aposta;
import com.uneb.lp3.cassino.model.ApostaSelecao;
import com.uneb.lp3.cassino.model.Apostador;
import com.uneb.lp3.cassino.model.Evento;
import com.uneb.lp3.cassino.model.OpcaoAposta;
import com.uneb.lp3.cassino.model.Transacao;
import com.uneb.lp3.cassino.repository.ApostaRepository;
import com.uneb.lp3.cassino.repository.ApostaSelecaoRepository;
import com.uneb.lp3.cassino.repository.ApostadorRepository;
import com.uneb.lp3.cassino.repository.EventoRepository;
import com.uneb.lp3.cassino.repository.OpcaoApostaRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

@ExtendWith(MockitoExtension.class)
class ApostaServiceTest {

    @Mock
    private ApostaRepository apostaRepository;

    @Mock
    private ApostaSelecaoRepository apostaSelecaoRepository;

    @Mock
    private ApostadorRepository apostadorRepository;

    @Mock
    private OpcaoApostaRepository opcaoApostaRepository;

    @Mock
    private EventoRepository eventoRepository;

    @Mock
    private ValidadorApostaService validadorApostaService;

    @Mock
    private CarteiraService carteiraService;

    private Clock clockFixo;
    private LocalDateTime agora;
    private ApostaService apostaService;

    @BeforeEach
    void configurar() {
        clockFixo = Clock.fixed(Instant.parse("2026-12-17T18:00:00Z"), ZoneOffset.UTC);
        agora = LocalDateTime.now(clockFixo);
        apostaService = new ApostaService(
                apostaRepository,
                apostaSelecaoRepository,
                apostadorRepository,
                opcaoApostaRepository,
                eventoRepository,
                validadorApostaService,
                carteiraService,
                new ApostaMapper(),
                clockFixo
        );
    }

    @Test
    void deveRegistrarApostaAdquirindoBloqueioDoEventoSalvandoComoPendenteEDebitandoViaCarteira() {
        Apostador apostador = criarApostador(1L, new BigDecimal("200.00"));
        Evento evento = criarEvento(10L, StatusEvento.ABERTO, agora.plusDays(1));
        OpcaoAposta opcao = criarOpcao(20L, evento, "Vitória Bahia", new BigDecimal("2.35"));
        Evento eventoBloqueado = criarEvento(10L, StatusEvento.ABERTO, agora.plusDays(1));

        when(apostadorRepository.findById(1L)).thenReturn(Optional.of(apostador));
        when(opcaoApostaRepository.findById(20L)).thenReturn(Optional.of(opcao));
        when(eventoRepository.buscarPorIdComBloqueio(10L)).thenReturn(Optional.of(eventoBloqueado));
        when(apostaRepository.save(any(Aposta.class))).thenAnswer(inv -> {
            Aposta salva = inv.getArgument(0);
            salva.setId(99L);
            return salva;
        });
        when(carteiraService.registrarTransacao(eq(apostador), eq(TipoTransacao.APOSTA), eq(new BigDecimal("50.00")), eq(99L)))
                .thenReturn(new Transacao(apostador, 99L, TipoTransacao.APOSTA, new BigDecimal("50.00"), new BigDecimal("150.00"), agora));

        ApostaResponseDTO resposta = apostaService.registrar(1L, new ApostaRequestDTO(20L, new BigDecimal("50")));

        InOrder ordem = inOrder(eventoRepository, validadorApostaService, apostaRepository, carteiraService);
        ordem.verify(eventoRepository).buscarPorIdComBloqueio(10L);
        ordem.verify(validadorApostaService).validar(apostador, opcao, new BigDecimal("50"));
        ordem.verify(apostaRepository).save(any(Aposta.class));
        ordem.verify(carteiraService).registrarTransacao(apostador, TipoTransacao.APOSTA, new BigDecimal("50.00"), 99L);

        assertThat(opcao.getEvento()).isSameAs(eventoBloqueado);

        ArgumentCaptor<Aposta> captor = ArgumentCaptor.forClass(Aposta.class);
        verify(apostaRepository).save(captor.capture());
        Aposta persistida = captor.getValue();
        assertThat(persistida.getApostador()).isSameAs(apostador);
        assertThat(persistida.getOpcaoAposta()).isSameAs(opcao);
        assertThat(persistida.getValor()).isEqualByComparingTo("50.00");
        assertThat(persistida.getValor().scale()).isEqualTo(2);
        assertThat(persistida.getOddRegistrada()).isEqualByComparingTo("2.35");
        assertThat(persistida.getOddRegistrada().scale()).isEqualTo(2);
        assertThat(persistida.getPremio()).isNull();
        assertThat(persistida.getStatus()).isEqualTo(StatusAposta.PENDENTE);
        assertThat(persistida.getDataHora()).isEqualTo(agora);

        assertThat(resposta.id()).isEqualTo(99L);
        assertThat(resposta.apostadorId()).isEqualTo(1L);
        assertThat(resposta.eventoId()).isEqualTo(10L);
        assertThat(resposta.opcaoId()).isEqualTo(20L);
        assertThat(resposta.eventoParticipantes()).isEqualTo("Bahia x Vitória");
        assertThat(resposta.opcaoDescricao()).isEqualTo("Vitória Bahia");
        assertThat(resposta.valor()).isEqualByComparingTo("50.00");
        assertThat(resposta.oddRegistrada()).isEqualByComparingTo("2.35");
        assertThat(resposta.retornoPotencial()).isEqualByComparingTo("117.50");
        assertThat(resposta.premio()).isNull();
        assertThat(resposta.status()).isEqualTo(StatusAposta.PENDENTE);
        assertThat(resposta.dataHora()).isEqualTo(agora);
        assertThat(resposta.multipla()).isFalse();
        assertThat(resposta.selecoes()).isEmpty();
    }

    @Test
    void deveLancarDadoInvalidoQuandoDtoOuOpcaoIdForemNulos() {
        assertThatThrownBy(() -> apostaService.registrar(1L, null))
                .isInstanceOf(DadoInvalidoException.class)
                .hasMessage("Os dados da aposta são obrigatórios");

        assertThatThrownBy(() -> apostaService.registrar(1L, new ApostaRequestDTO(null, new BigDecimal("10.00"))))
                .isInstanceOf(DadoInvalidoException.class)
                .hasMessage("A opção de aposta é obrigatória");

        verify(apostadorRepository, never()).findById(anyLong());
        verify(apostaRepository, never()).save(any());
        verify(carteiraService, never()).registrarTransacao(any(Apostador.class), any(), any(), any());
    }

    @Test
    void deveLancarRegraNegocioQuandoApostadorIdForNulo() {
        ApostaRequestDTO dto = new ApostaRequestDTO(20L, new BigDecimal("10.00"));

        assertThatThrownBy(() -> apostaService.registrar(null, dto))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessage("Apenas usuários vinculados a um apostador podem registrar apostas");

        verify(apostadorRepository, never()).findById(anyLong());
        verify(apostaRepository, never()).save(any());
        verify(carteiraService, never()).registrarTransacao(any(Apostador.class), any(), any(), any());
    }

    @Test
    void deveLancarRegistroNaoEncontradoQuandoApostadorNaoExistir() {
        when(apostadorRepository.findById(404L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> apostaService.registrar(404L, new ApostaRequestDTO(20L, new BigDecimal("10.00"))))
                .isInstanceOf(RegistroNaoEncontradoException.class)
                .hasMessage("Registro não encontrado com o id: 404");

        verify(opcaoApostaRepository, never()).findById(anyLong());
        verify(eventoRepository, never()).buscarPorIdComBloqueio(anyLong());
        verify(apostaRepository, never()).save(any());
        verify(carteiraService, never()).registrarTransacao(any(Apostador.class), any(), any(), any());
    }

    @Test
    void deveLancarRegistroNaoEncontradoQuandoOpcaoApostaNaoExistir() {
        Apostador apostador = criarApostador(1L, new BigDecimal("100.00"));
        when(apostadorRepository.findById(1L)).thenReturn(Optional.of(apostador));
        when(opcaoApostaRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> apostaService.registrar(1L, new ApostaRequestDTO(999L, new BigDecimal("10.00"))))
                .isInstanceOf(RegistroNaoEncontradoException.class)
                .hasMessage("Registro não encontrado com o id: 999");

        verify(eventoRepository, never()).buscarPorIdComBloqueio(anyLong());
        verify(apostaRepository, never()).save(any());
        verify(carteiraService, never()).registrarTransacao(any(Apostador.class), any(), any(), any());
    }

    @Test
    void deveLancarRegistroNaoEncontradoQuandoEventoNaoExistirAoAdquirirBloqueio() {
        Apostador apostador = criarApostador(1L, new BigDecimal("100.00"));
        Evento evento = criarEvento(10L, StatusEvento.ABERTO, agora.plusDays(1));
        OpcaoAposta opcao = criarOpcao(20L, evento, "Vitória Bahia", new BigDecimal("2.10"));

        when(apostadorRepository.findById(1L)).thenReturn(Optional.of(apostador));
        when(opcaoApostaRepository.findById(20L)).thenReturn(Optional.of(opcao));
        when(eventoRepository.buscarPorIdComBloqueio(10L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> apostaService.registrar(1L, new ApostaRequestDTO(20L, new BigDecimal("10.00"))))
                .isInstanceOf(RegistroNaoEncontradoException.class)
                .hasMessage("Registro não encontrado com o id: 10");

        verify(validadorApostaService, never()).validar(any(), any(), any());
        verify(apostaRepository, never()).save(any());
        verify(carteiraService, never()).registrarTransacao(any(Apostador.class), any(), any(), any());
    }

    @Test
    void naoDevePersistirOuDebitarQuandoValidacaoFalhar() {
        Apostador apostador = criarApostador(1L, new BigDecimal("5.00"));
        Evento evento = criarEvento(10L, StatusEvento.ABERTO, agora.plusDays(1));
        OpcaoAposta opcao = criarOpcao(20L, evento, "Vitória Bahia", new BigDecimal("2.10"));

        when(apostadorRepository.findById(1L)).thenReturn(Optional.of(apostador));
        when(opcaoApostaRepository.findById(20L)).thenReturn(Optional.of(opcao));
        when(eventoRepository.buscarPorIdComBloqueio(10L)).thenReturn(Optional.of(evento));
        doThrow(new SaldoInsuficienteException("Saldo insuficiente para realizar a aposta"))
                .when(validadorApostaService).validar(apostador, opcao, new BigDecimal("50.00"));

        assertThatThrownBy(() -> apostaService.registrar(1L, new ApostaRequestDTO(20L, new BigDecimal("50.00"))))
                .isInstanceOf(SaldoInsuficienteException.class)
                .hasMessage("Saldo insuficiente para realizar a aposta");

        verify(apostaRepository, never()).save(any());
        verify(carteiraService, never()).registrarTransacao(any(Apostador.class), any(), any(), any());
    }

    @Test
    void devePropagarEventoNaoAbertoQuandoOpcaoNaoPossuirEvento() {
        Apostador apostador = criarApostador(1L, new BigDecimal("100.00"));
        OpcaoAposta opcaoSemEvento = new OpcaoAposta(null, "Vitória", new BigDecimal("2.00"));
        opcaoSemEvento.setId(20L);

        when(apostadorRepository.findById(1L)).thenReturn(Optional.of(apostador));
        when(opcaoApostaRepository.findById(20L)).thenReturn(Optional.of(opcaoSemEvento));

        assertThatThrownBy(() -> apostaService.registrar(1L, new ApostaRequestDTO(20L, new BigDecimal("10.00"))))
                .isInstanceOf(EventoNaoAbertoException.class)
                .hasMessage("Não é possível apostar em um evento que não está aberto");

        verify(eventoRepository, never()).buscarPorIdComBloqueio(anyLong());
        verify(apostaRepository, never()).save(any());
        verify(carteiraService, never()).registrarTransacao(any(Apostador.class), any(), any(), any());
    }

    @Test
    void deveRegistrarApostaMultiplaBloqueandoEventosEmOrdemCrescenteESalvandoSelecoes() {
        Apostador apostador = criarApostador(1L, new BigDecimal("200.00"));
        Evento eventoMaior = criarEvento(30L, StatusEvento.ABERTO, agora.plusDays(2));
        Evento eventoMenor = criarEvento(10L, StatusEvento.ABERTO, agora.plusDays(1));
        OpcaoAposta op1 = criarOpcao(201L, eventoMaior, "Vitória A", new BigDecimal("2.10"));
        OpcaoAposta op2 = criarOpcao(202L, eventoMenor, "Vitória B", new BigDecimal("1.85"));

        Evento eventoMenorBloqueado = criarEvento(10L, StatusEvento.ABERTO, agora.plusDays(1));
        Evento eventoMaiorBloqueado = criarEvento(30L, StatusEvento.ABERTO, agora.plusDays(2));

        when(apostadorRepository.findById(1L)).thenReturn(Optional.of(apostador));
        when(opcaoApostaRepository.findAllById(List.of(201L, 202L))).thenReturn(List.of(op1, op2));
        when(eventoRepository.buscarPorIdComBloqueio(10L)).thenReturn(Optional.of(eventoMenorBloqueado));
        when(eventoRepository.buscarPorIdComBloqueio(30L)).thenReturn(Optional.of(eventoMaiorBloqueado));
        when(apostaRepository.save(any(Aposta.class))).thenAnswer(inv -> {
            Aposta salva = inv.getArgument(0);
            salva.setId(500L);
            long seq = 1L;
            for (ApostaSelecao selecao : salva.getSelecoes()) {
                selecao.setId(seq++);
            }
            return salva;
        });
        when(carteiraService.registrarTransacao(eq(apostador), eq(TipoTransacao.APOSTA), eq(new BigDecimal("40.00")), eq(500L)))
                .thenReturn(new Transacao(apostador, 500L, TipoTransacao.APOSTA, new BigDecimal("40.00"), new BigDecimal("160.00"), agora));

        // 2.10 * 1.85 = 3.885 -> HALF_UP = 3.89; 40.00 * 3.89 = 155.60
        ApostaResponseDTO resposta = apostaService.registrar(
                1L, ApostaRequestDTO.multipla(List.of(201L, 202L), new BigDecimal("40")));

        InOrder ordem = inOrder(eventoRepository, validadorApostaService, apostaRepository, carteiraService);
        ordem.verify(eventoRepository).buscarPorIdComBloqueio(10L);
        ordem.verify(eventoRepository).buscarPorIdComBloqueio(30L);
        ordem.verify(validadorApostaService).validarMultipla(apostador, List.of(op1, op2), new BigDecimal("40"));
        ordem.verify(apostaRepository).save(any(Aposta.class));
        ordem.verify(carteiraService).registrarTransacao(apostador, TipoTransacao.APOSTA, new BigDecimal("40.00"), 500L);

        assertThat(op1.getEvento()).isSameAs(eventoMaiorBloqueado);
        assertThat(op2.getEvento()).isSameAs(eventoMenorBloqueado);

        ArgumentCaptor<Aposta> captor = ArgumentCaptor.forClass(Aposta.class);
        verify(apostaRepository).save(captor.capture());
        Aposta persistida = captor.getValue();
        assertThat(persistida.getOpcaoAposta()).isNull();
        assertThat(persistida.getOddRegistrada()).isEqualByComparingTo("3.89");
        assertThat(persistida.getSelecoes()).hasSize(2);
        assertThat(persistida.getSelecoes().get(0).getOddRegistrada()).isEqualByComparingTo("2.10");
        assertThat(persistida.getSelecoes().get(1).getOddRegistrada()).isEqualByComparingTo("1.85");
        assertThat(persistida.getSelecoes()).allMatch(s -> s.getStatus() == StatusAposta.PENDENTE);

        assertThat(resposta.id()).isEqualTo(500L);
        assertThat(resposta.multipla()).isTrue();
        assertThat(resposta.eventoId()).isNull();
        assertThat(resposta.opcaoId()).isNull();
        assertThat(resposta.eventoParticipantes()).isNull();
        assertThat(resposta.opcaoDescricao()).isNull();
        assertThat(resposta.oddRegistrada()).isEqualByComparingTo("3.89");
        assertThat(resposta.retornoPotencial()).isEqualByComparingTo("155.60");
        assertThat(resposta.selecoes()).hasSize(2);
        assertThat(resposta.selecoes().get(0).opcaoId()).isEqualTo(201L);
        assertThat(resposta.selecoes().get(1).opcaoId()).isEqualTo(202L);
    }

    @Test
    void deveRejeitarApostaMultiplaComIdsDuplicadosOuOpcoesDoMesmoEventoComRegraNegocio() {
        Apostador apostador = criarApostador(1L, new BigDecimal("200.00"));
        Evento evento = criarEvento(10L, StatusEvento.ABERTO, agora.plusDays(1));
        OpcaoAposta op1 = criarOpcao(201L, evento, "Vitória Casa", new BigDecimal("2.10"));
        OpcaoAposta op2 = criarOpcao(202L, evento, "Empate", new BigDecimal("3.10"));

        when(apostadorRepository.findById(1L)).thenReturn(Optional.of(apostador));
        when(opcaoApostaRepository.findAllById(List.of(201L))).thenReturn(List.of(op1));
        when(opcaoApostaRepository.findAllById(List.of(201L, 202L))).thenReturn(List.of(op1, op2));

        assertThatThrownBy(() -> apostaService.registrar(
                1L, ApostaRequestDTO.multipla(List.of(201L, 201L), new BigDecimal("20.00"))))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessage("Não é possível selecionar mais de uma opção do mesmo evento");

        assertThatThrownBy(() -> apostaService.registrar(
                1L, ApostaRequestDTO.multipla(List.of(201L, 202L), new BigDecimal("20.00"))))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessage("Não é possível selecionar mais de uma opção do mesmo evento");

        verify(eventoRepository, never()).buscarPorIdComBloqueio(anyLong());
        verify(apostaRepository, never()).save(any());
    }

    @Test
    void deveValidarEstruturaDeApostaMultiplaEPropagarOpcaoInexistente() {
        assertThatThrownBy(() -> apostaService.registrar(
                1L, new ApostaRequestDTO(20L, List.of(20L, 21L), new BigDecimal("10.00"))))
                .isInstanceOf(DadoInvalidoException.class)
                .hasMessage("Informe apenas uma opção simples ou uma lista de seleções");

        assertThatThrownBy(() -> apostaService.registrar(
                1L, ApostaRequestDTO.multipla(List.of(20L), new BigDecimal("10.00"))))
                .isInstanceOf(DadoInvalidoException.class)
                .hasMessage("A aposta múltipla exige pelo menos duas seleções");

        assertThatThrownBy(() -> apostaService.registrar(
                1L, ApostaRequestDTO.multipla(Arrays.asList(20L, null), new BigDecimal("10.00"))))
                .isInstanceOf(DadoInvalidoException.class)
                .hasMessage("O identificador da opção de aposta é obrigatório");

        assertThatThrownBy(() -> apostaService.registrar(
                1L, ApostaRequestDTO.multipla(List.of(20L, 0L), new BigDecimal("10.00"))))
                .isInstanceOf(DadoInvalidoException.class)
                .hasMessage("O identificador da opção de aposta deve ser positivo");

        Apostador apostador = criarApostador(1L, new BigDecimal("100.00"));
        Evento evento = criarEvento(10L, StatusEvento.ABERTO, agora.plusDays(1));
        OpcaoAposta op1 = criarOpcao(20L, evento, "Vitória", new BigDecimal("2.00"));
        when(apostadorRepository.findById(1L)).thenReturn(Optional.of(apostador));
        when(opcaoApostaRepository.findAllById(List.of(20L, 999L))).thenReturn(List.of(op1));

        assertThatThrownBy(() -> apostaService.registrar(
                1L, ApostaRequestDTO.multipla(List.of(20L, 999L), new BigDecimal("10.00"))))
                .isInstanceOf(RegistroNaoEncontradoException.class)
                .hasMessage("Registro não encontrado com o id: 999");

        verify(apostaRepository, never()).save(any());
    }

    @Test
    void deveListarHistoricoPaginadoComCarregamentoEmLoteDeSelecoesESemNPlusOne() {
        Apostador apostador = criarApostador(1L, new BigDecimal("100.00"));
        Evento evento1 = criarEvento(10L, StatusEvento.ABERTO, agora.plusDays(1));
        Evento evento2 = criarEvento(11L, StatusEvento.ABERTO, agora.plusDays(2));
        OpcaoAposta op1 = criarOpcao(20L, evento1, "Vitória Casa", new BigDecimal("2.10"));
        OpcaoAposta op2 = criarOpcao(21L, evento2, "Empate", new BigDecimal("3.00"));

        Aposta simples = new Aposta(
                apostador, op1, new BigDecimal("25.00"), new BigDecimal("2.10"),
                null, StatusAposta.PENDENTE, agora);
        simples.setId(101L);

        Aposta multipla = new Aposta(
                apostador, null, new BigDecimal("10.00"), new BigDecimal("6.30"),
                new BigDecimal("63.00"), StatusAposta.GANHA, agora.minusHours(1));
        multipla.setId(100L);

        ApostaSelecao sel1 = new ApostaSelecao(multipla, op1, new BigDecimal("2.10"), StatusAposta.GANHA);
        sel1.setId(1L);
        ApostaSelecao sel2 = new ApostaSelecao(multipla, op2, new BigDecimal("3.00"), StatusAposta.GANHA);
        sel2.setId(2L);

        Pageable esperado = PageRequest.of(0, 10, Sort.by(Sort.Order.desc("dataHora"), Sort.Order.desc("id")));
        when(apostaRepository.buscarHistoricoPorApostador(1L, null, esperado))
                .thenReturn(new PageImpl<>(List.of(simples, multipla), esperado, 2));
        when(apostaSelecaoRepository.buscarPorApostaIdsComDetalhes(List.of(101L, 100L)))
                .thenReturn(List.of(sel1, sel2));

        PageDTO<ApostaResponseDTO> pagina = apostaService.listarHistorico(1L, null, 0, 10);

        assertThat(pagina.totalElements()).isEqualTo(2L);
        assertThat(pagina.totalPages()).isEqualTo(1);
        assertThat(pagina.content()).hasSize(2);

        ApostaResponseDTO dtoSimples = pagina.content().get(0);
        assertThat(dtoSimples.id()).isEqualTo(101L);
        assertThat(dtoSimples.multipla()).isFalse();
        assertThat(dtoSimples.opcaoId()).isEqualTo(20L);
        assertThat(dtoSimples.selecoes()).isEmpty();

        ApostaResponseDTO dtoMultipla = pagina.content().get(1);
        assertThat(dtoMultipla.id()).isEqualTo(100L);
        assertThat(dtoMultipla.multipla()).isTrue();
        assertThat(dtoMultipla.opcaoId()).isNull();
        assertThat(dtoMultipla.selecoes()).hasSize(2);
        assertThat(dtoMultipla.selecoes().get(0).id()).isEqualTo(1L);
        assertThat(dtoMultipla.selecoes().get(1).id()).isEqualTo(2L);
    }

    @Test
    void deveRetornarHistoricoVazioSemConsultarSelecoesERejeitarApostadorNulo() {
        assertThatThrownBy(() -> apostaService.listarHistorico(null, null, 0, 10))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessage("Apenas usuários vinculados a um apostador podem consultar suas apostas");

        Pageable esperado = PageRequest.of(0, 10, Sort.by(Sort.Order.desc("dataHora"), Sort.Order.desc("id")));
        when(apostaRepository.buscarHistoricoPorApostador(1L, StatusAposta.GANHA, esperado))
                .thenReturn(Page.empty(esperado));

        PageDTO<ApostaResponseDTO> pagina = apostaService.listarHistorico(1L, StatusAposta.GANHA, 0, 10);

        assertThat(pagina.content()).isEmpty();
        assertThat(pagina.totalElements()).isZero();
        assertThat(pagina.totalPages()).isZero();
        verify(apostaSelecaoRepository, never()).buscarPorApostaIdsComDetalhes(any());
    }

    private Apostador criarApostador(Long id, BigDecimal saldo) {
        Apostador apostador = new Apostador("Apostador Teste", "apostador@cassino.com", LocalDate.of(1995, 4, 10), saldo);
        apostador.setId(id);
        apostador.setVersao(0L);
        return apostador;
    }

    private Evento criarEvento(Long id, StatusEvento status, LocalDateTime inicio) {
        Evento evento = new Evento("Bahia x Vitória", "Futebol", inicio, status);
        evento.setId(id);
        return evento;
    }

    private OpcaoAposta criarOpcao(Long id, Evento evento, String descricao, BigDecimal odd) {
        OpcaoAposta opcao = new OpcaoAposta(evento, descricao, odd);
        opcao.setId(id);
        return opcao;
    }
}
