package com.uneb.lp3.cassino.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.uneb.lp3.cassino.dto.OpcaoApostaRequestDTO;
import com.uneb.lp3.cassino.dto.OpcaoApostaResponseDTO;
import com.uneb.lp3.cassino.dto.mapper.OpcaoApostaMapper;
import com.uneb.lp3.cassino.enums.StatusEvento;
import com.uneb.lp3.cassino.exception.DadoInvalidoException;
import com.uneb.lp3.cassino.exception.RegistroNaoEncontradoException;
import com.uneb.lp3.cassino.exception.RegraNegocioException;
import com.uneb.lp3.cassino.model.Evento;
import com.uneb.lp3.cassino.model.OpcaoAposta;
import com.uneb.lp3.cassino.repository.EventoRepository;
import com.uneb.lp3.cassino.repository.OpcaoApostaRepository;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class OpcaoApostaServiceTest {

    @Mock
    private OpcaoApostaRepository opcaoApostaRepository;

    @Mock
    private EventoRepository eventoRepository;

    @Mock
    private VerificadorApostasOpcao verificadorApostasOpcao;

    private OpcaoApostaService opcaoApostaService;

    private LocalDateTime dataPadrao;

    @BeforeEach
    void configurar() {
        opcaoApostaService = new OpcaoApostaService(
                opcaoApostaRepository,
                eventoRepository,
                new OpcaoApostaMapper(),
                verificadorApostasOpcao
        );
        dataPadrao = LocalDateTime.of(2026, 12, 20, 19, 30);
    }

    @Test
    void deveListarOpcoesDeEventoExistenteOrdenadasPorId() {
        Evento evento = criarEvento(1L, StatusEvento.ABERTO);
        OpcaoAposta opcao1 = criarOpcao(10L, evento, "Vitória Bahia", new BigDecimal("2.10"));
        OpcaoAposta opcao2 = criarOpcao(11L, evento, "Empate", new BigDecimal("3.25"));

        when(eventoRepository.existsById(1L)).thenReturn(true);
        when(opcaoApostaRepository.findByEventoIdOrderByIdAsc(1L)).thenReturn(List.of(opcao1, opcao2));

        List<OpcaoApostaResponseDTO> resultado = opcaoApostaService.listarPorEvento(1L);

        assertThat(resultado).hasSize(2);
        assertThat(resultado.get(0)).isEqualTo(new OpcaoApostaResponseDTO(10L, 1L, "Vitória Bahia", new BigDecimal("2.10")));
        assertThat(resultado.get(1)).isEqualTo(new OpcaoApostaResponseDTO(11L, 1L, "Empate", new BigDecimal("3.25")));
    }

    @Test
    void deveLancarRegistroNaoEncontradoAoListarDeEventoInexistente() {
        when(eventoRepository.existsById(999L)).thenReturn(false);

        assertThatThrownBy(() -> opcaoApostaService.listarPorEvento(999L))
                .isInstanceOf(RegistroNaoEncontradoException.class)
                .hasMessage("Registro não encontrado com o id: 999");

        verify(opcaoApostaRepository, never()).findByEventoIdOrderByIdAsc(anyLong());
    }

    @Test
    void deveCriarOpcaoEmEventoAbertoNormalizandoDescricaoEOdd() {
        Evento evento = criarEvento(1L, StatusEvento.ABERTO);
        OpcaoApostaRequestDTO request = new OpcaoApostaRequestDTO("  Vitória Bahia  ", new BigDecimal("2.1"));

        when(eventoRepository.findById(1L)).thenReturn(Optional.of(evento));
        when(opcaoApostaRepository.existsByEventoIdAndDescricaoIgnoreCase(1L, "Vitória Bahia")).thenReturn(false);
        when(opcaoApostaRepository.save(any(OpcaoAposta.class))).thenAnswer(invocation -> {
            OpcaoAposta salva = invocation.getArgument(0);
            salva.setId(50L);
            return salva;
        });

        OpcaoApostaResponseDTO resposta = opcaoApostaService.criar(1L, request);

        ArgumentCaptor<OpcaoAposta> captor = ArgumentCaptor.forClass(OpcaoAposta.class);
        verify(opcaoApostaRepository).save(captor.capture());
        OpcaoAposta persistida = captor.getValue();

        assertThat(persistida.getDescricao()).isEqualTo("Vitória Bahia");
        assertThat(persistida.getOdd()).isEqualByComparingTo("2.10");
        assertThat(persistida.getOdd().scale()).isEqualTo(2);
        assertThat(evento.getOpcoes()).containsExactly(persistida);
        assertThat(resposta).isEqualTo(new OpcaoApostaResponseDTO(50L, 1L, "Vitória Bahia", new BigDecimal("2.10")));
    }

    @ParameterizedTest
    @MethodSource("oddsValidasLimite")
    void deveCriarOpcaoComOddsValidasNosLimites(BigDecimal oddEntrada, BigDecimal oddEsperada) {
        Evento evento = criarEvento(1L, StatusEvento.ABERTO);
        OpcaoApostaRequestDTO request = new OpcaoApostaRequestDTO("Placar Exato", oddEntrada);

        when(eventoRepository.findById(1L)).thenReturn(Optional.of(evento));
        when(opcaoApostaRepository.existsByEventoIdAndDescricaoIgnoreCase(1L, "Placar Exato")).thenReturn(false);
        when(opcaoApostaRepository.save(any(OpcaoAposta.class))).thenAnswer(invocation -> {
            OpcaoAposta salva = invocation.getArgument(0);
            salva.setId(51L);
            return salva;
        });

        OpcaoApostaResponseDTO resposta = opcaoApostaService.criar(1L, request);

        assertThat(resposta.odd()).isEqualTo(oddEsperada);
    }

    @ParameterizedTest
    @MethodSource("oddsInvalidas")
    void deveLancarDadoInvalidoAoCriarComOddInvalida(BigDecimal oddInvalida) {
        OpcaoApostaRequestDTO request = new OpcaoApostaRequestDTO("Vitória", oddInvalida);

        assertThatThrownBy(() -> opcaoApostaService.criar(1L, request))
                .isInstanceOf(DadoInvalidoException.class);

        verify(eventoRepository, never()).findById(anyLong());
        verify(opcaoApostaRepository, never()).save(any(OpcaoAposta.class));
    }

    @Test
    void deveLancarDadoInvalidoAoCriarComDescricaoEmBranco() {
        OpcaoApostaRequestDTO request = new OpcaoApostaRequestDTO("   ", new BigDecimal("2.00"));

        assertThatThrownBy(() -> opcaoApostaService.criar(1L, request))
                .isInstanceOf(DadoInvalidoException.class)
                .hasMessage("A descrição é obrigatória");

        verify(eventoRepository, never()).findById(anyLong());
    }

    @Test
    void deveLancarRegistroNaoEncontradoAoCriarEmEventoInexistente() {
        OpcaoApostaRequestDTO request = new OpcaoApostaRequestDTO("Vitória", new BigDecimal("2.00"));
        when(eventoRepository.findById(404L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> opcaoApostaService.criar(404L, request))
                .isInstanceOf(RegistroNaoEncontradoException.class)
                .hasMessage("Registro não encontrado com o id: 404");

        verify(opcaoApostaRepository, never()).save(any(OpcaoAposta.class));
    }

    @ParameterizedTest
    @EnumSource(value = StatusEvento.class, names = {"ENCERRADO", "CANCELADO"})
    void deveLancarRegraNegocioAoCriarEmEventoNaoAberto(StatusEvento statusBloqueado) {
        Evento evento = criarEvento(2L, statusBloqueado);
        OpcaoApostaRequestDTO request = new OpcaoApostaRequestDTO("Empate", new BigDecimal("3.00"));
        when(eventoRepository.findById(2L)).thenReturn(Optional.of(evento));

        assertThatThrownBy(() -> opcaoApostaService.criar(2L, request))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessage("Apenas eventos com status ABERTO podem receber opções de aposta");

        verify(opcaoApostaRepository, never()).save(any(OpcaoAposta.class));
    }

    @Test
    void deveLancarRegraNegocioAoCriarOpcaoDuplicadaNoMesmoEvento() {
        Evento evento = criarEvento(1L, StatusEvento.ABERTO);
        OpcaoApostaRequestDTO request = new OpcaoApostaRequestDTO("  empate ", new BigDecimal("3.10"));
        when(eventoRepository.findById(1L)).thenReturn(Optional.of(evento));
        when(opcaoApostaRepository.existsByEventoIdAndDescricaoIgnoreCase(1L, "empate")).thenReturn(true);

        assertThatThrownBy(() -> opcaoApostaService.criar(1L, request))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessage("Já existe uma opção de aposta com esta descrição para este evento");

        verify(opcaoApostaRepository, never()).save(any(OpcaoAposta.class));
    }

    @Test
    void deveAtualizarOpcaoDeEventoAbertoNormalizandoDescricaoEOdd() {
        Evento evento = criarEvento(1L, StatusEvento.ABERTO);
        OpcaoAposta existente = criarOpcao(15L, evento, "Vitória Bahia", new BigDecimal("2.10"));
        OpcaoApostaRequestDTO request = new OpcaoApostaRequestDTO("  Vitória EC Bahia  ", new BigDecimal("2.500"));

        when(opcaoApostaRepository.findById(15L)).thenReturn(Optional.of(existente));
        when(opcaoApostaRepository.existsByEventoIdAndDescricaoIgnoreCaseAndIdNot(1L, "Vitória EC Bahia", 15L))
                .thenReturn(false);
        when(opcaoApostaRepository.save(any(OpcaoAposta.class))).thenAnswer(invocation -> invocation.getArgument(0));

        OpcaoApostaResponseDTO resposta = opcaoApostaService.atualizar(15L, request);

        verify(opcaoApostaRepository).save(existente);
        assertThat(resposta).isEqualTo(new OpcaoApostaResponseDTO(15L, 1L, "Vitória EC Bahia", new BigDecimal("2.50")));
        assertThat(resposta.odd().scale()).isEqualTo(2);
    }

    @ParameterizedTest
    @MethodSource("oddsInvalidas")
    void deveLancarDadoInvalidoAoAtualizarComOddInvalida(BigDecimal oddInvalida) {
        OpcaoApostaRequestDTO request = new OpcaoApostaRequestDTO("Empate", oddInvalida);

        assertThatThrownBy(() -> opcaoApostaService.atualizar(15L, request))
                .isInstanceOf(DadoInvalidoException.class);

        verify(opcaoApostaRepository, never()).findById(anyLong());
        verify(opcaoApostaRepository, never()).save(any(OpcaoAposta.class));
    }

    @Test
    void deveLancarRegistroNaoEncontradoAoAtualizarOpcaoInexistente() {
        OpcaoApostaRequestDTO request = new OpcaoApostaRequestDTO("Empate", new BigDecimal("3.00"));
        when(opcaoApostaRepository.findById(777L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> opcaoApostaService.atualizar(777L, request))
                .isInstanceOf(RegistroNaoEncontradoException.class)
                .hasMessage("Registro não encontrado com o id: 777");

        verify(opcaoApostaRepository, never()).save(any(OpcaoAposta.class));
    }

    @ParameterizedTest
    @EnumSource(value = StatusEvento.class, names = {"ENCERRADO", "CANCELADO"})
    void deveLancarRegraNegocioAoAtualizarOpcaoDeEventoNaoAberto(StatusEvento statusBloqueado) {
        Evento evento = criarEvento(5L, statusBloqueado);
        OpcaoAposta existente = criarOpcao(20L, evento, "Empate", new BigDecimal("3.10"));
        OpcaoApostaRequestDTO request = new OpcaoApostaRequestDTO("Novo Empate", new BigDecimal("3.50"));

        when(opcaoApostaRepository.findById(20L)).thenReturn(Optional.of(existente));

        assertThatThrownBy(() -> opcaoApostaService.atualizar(20L, request))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessage("Apenas opções de eventos com status ABERTO podem ser alteradas");

        verify(opcaoApostaRepository, never()).existsByEventoIdAndDescricaoIgnoreCaseAndIdNot(anyLong(), anyString(), anyLong());
        verify(opcaoApostaRepository, never()).save(any(OpcaoAposta.class));
    }

    @Test
    void deveLancarRegraNegocioAoAtualizarParaDescricaoDuplicadaNoMesmoEvento() {
        Evento evento = criarEvento(1L, StatusEvento.ABERTO);
        OpcaoAposta existente = criarOpcao(21L, evento, "Empate", new BigDecimal("3.10"));
        OpcaoApostaRequestDTO request = new OpcaoApostaRequestDTO("  VITÓRIA BAHIA ", new BigDecimal("2.20"));

        when(opcaoApostaRepository.findById(21L)).thenReturn(Optional.of(existente));
        when(opcaoApostaRepository.existsByEventoIdAndDescricaoIgnoreCaseAndIdNot(1L, "VITÓRIA BAHIA", 21L))
                .thenReturn(true);

        assertThatThrownBy(() -> opcaoApostaService.atualizar(21L, request))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessage("Já existe uma opção de aposta com esta descrição para este evento");

        verify(opcaoApostaRepository, never()).save(any(OpcaoAposta.class));
    }

    @Test
    void deveExcluirOpcaoDeEventoAbertoSemApostasVinculadas() {
        Evento evento = criarEvento(1L, StatusEvento.ABERTO);
        OpcaoAposta existente = criarOpcao(30L, evento, "Empate", new BigDecimal("3.20"));

        when(opcaoApostaRepository.findById(30L)).thenReturn(Optional.of(existente));
        when(verificadorApostasOpcao.possuiApostasVinculadas(30L)).thenReturn(false);

        opcaoApostaService.excluir(30L);

        verify(verificadorApostasOpcao).possuiApostasVinculadas(30L);
        verify(opcaoApostaRepository).delete(existente);
        assertThat(existente.getEvento()).isSameAs(evento);
    }

    @Test
    void deveLancarRegistroNaoEncontradoAoExcluirOpcaoInexistente() {
        when(opcaoApostaRepository.findById(888L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> opcaoApostaService.excluir(888L))
                .isInstanceOf(RegistroNaoEncontradoException.class)
                .hasMessage("Registro não encontrado com o id: 888");

        verify(verificadorApostasOpcao, never()).possuiApostasVinculadas(anyLong());
        verify(opcaoApostaRepository, never()).delete(any(OpcaoAposta.class));
    }

    @ParameterizedTest
    @EnumSource(value = StatusEvento.class, names = {"ENCERRADO", "CANCELADO"})
    void deveLancarRegraNegocioAoExcluirOpcaoDeEventoNaoAberto(StatusEvento statusBloqueado) {
        Evento evento = criarEvento(5L, statusBloqueado);
        OpcaoAposta existente = criarOpcao(31L, evento, "Empate", new BigDecimal("3.20"));

        when(opcaoApostaRepository.findById(31L)).thenReturn(Optional.of(existente));

        assertThatThrownBy(() -> opcaoApostaService.excluir(31L))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessage("Apenas opções de eventos com status ABERTO podem ser removidas");

        verify(verificadorApostasOpcao, never()).possuiApostasVinculadas(anyLong());
        verify(opcaoApostaRepository, never()).delete(any(OpcaoAposta.class));
    }

    @Test
    void deveLancarRegraNegocioAoExcluirOpcaoComApostasVinculadas() {
        Evento evento = criarEvento(1L, StatusEvento.ABERTO);
        OpcaoAposta existente = criarOpcao(32L, evento, "Vitória Bahia", new BigDecimal("2.10"));

        when(opcaoApostaRepository.findById(32L)).thenReturn(Optional.of(existente));
        when(verificadorApostasOpcao.possuiApostasVinculadas(32L)).thenReturn(true);

        assertThatThrownBy(() -> opcaoApostaService.excluir(32L))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessage("Não é possível remover uma opção de aposta com apostas vinculadas");

        verify(opcaoApostaRepository, never()).delete(any(OpcaoAposta.class));
    }

    private static Stream<org.junit.jupiter.params.provider.Arguments> oddsValidasLimite() {
        return Stream.of(
                org.junit.jupiter.params.provider.Arguments.of(new BigDecimal("1.01"), new BigDecimal("1.01")),
                org.junit.jupiter.params.provider.Arguments.of(new BigDecimal("2.100"), new BigDecimal("2.10")),
                org.junit.jupiter.params.provider.Arguments.of(new BigDecimal("3"), new BigDecimal("3.00")),
                org.junit.jupiter.params.provider.Arguments.of(new BigDecimal("9999.99"), new BigDecimal("9999.99"))
        );
    }

    private static Stream<BigDecimal> oddsInvalidas() {
        return Stream.of(
                null,
                new BigDecimal("1.00"),
                new BigDecimal("0.50"),
                new BigDecimal("-2.00"),
                new BigDecimal("1.001"),
                new BigDecimal("10000.00")
        );
    }

    private Evento criarEvento(Long id, StatusEvento status) {
        Evento evento = new Evento("Bahia x Vitória", "Futebol", dataPadrao, status);
        evento.setId(id);
        return evento;
    }

    private OpcaoAposta criarOpcao(Long id, Evento evento, String descricao, BigDecimal odd) {
        OpcaoAposta opcao = new OpcaoAposta(evento, descricao, odd);
        opcao.setId(id);
        return opcao;
    }
}
