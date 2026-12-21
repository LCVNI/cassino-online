package com.uneb.lp3.cassino.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.uneb.lp3.cassino.dto.EventoRequestDTO;
import com.uneb.lp3.cassino.dto.EventoResponseDTO;
import com.uneb.lp3.cassino.dto.PageDTO;
import com.uneb.lp3.cassino.dto.mapper.EventoMapper;
import com.uneb.lp3.cassino.enums.StatusEvento;
import com.uneb.lp3.cassino.exception.RegistroNaoEncontradoException;
import com.uneb.lp3.cassino.exception.RegraNegocioException;
import com.uneb.lp3.cassino.model.Evento;
import com.uneb.lp3.cassino.repository.EventoRepository;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

@ExtendWith(MockitoExtension.class)
class EventoServiceTest {

    @Mock
    private EventoRepository eventoRepository;

    private EventoService eventoService;

    private LocalDateTime dataPadrao;

    @BeforeEach
    void configurar() {
        eventoService = new EventoService(eventoRepository, new EventoMapper());
        dataPadrao = LocalDateTime.of(2026, 12, 20, 19, 30);
    }

    @Test
    void deveListarSemFiltrosComOrdenacaoPadraoPorIdDesc() {
        Evento evento = criarEventoEntidade(10L, "Bahia x Vitória", "Futebol", dataPadrao, StatusEvento.ABERTO);
        Pageable esperado = PageRequest.of(0, 10, Sort.by(Sort.Direction.DESC, "id"));
        Page<Evento> pagina = new PageImpl<>(List.of(evento), esperado, 1);
        when(eventoRepository.findAll(esperado)).thenReturn(pagina);

        PageDTO<EventoResponseDTO> resultado = eventoService.listar(null, null, 0, 10);

        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(eventoRepository).findAll(captor.capture());
        assertThat(captor.getValue().getSort()).isEqualTo(Sort.by(Sort.Direction.DESC, "id"));
        assertThat(resultado.content()).hasSize(1);
        assertThat(resultado.content().get(0).id()).isEqualTo(10L);
        assertThat(resultado.totalElements()).isEqualTo(1L);
        assertThat(resultado.totalPages()).isEqualTo(1);
    }

    @Test
    void deveListarTratandoModalidadeEmBrancoComoNula() {
        Pageable esperado = PageRequest.of(1, 5, Sort.by(Sort.Direction.DESC, "id"));
        Page<Evento> pagina = new PageImpl<>(List.of(), esperado, 0);
        when(eventoRepository.findAll(esperado)).thenReturn(pagina);

        PageDTO<EventoResponseDTO> resultado = eventoService.listar(null, "   ", 1, 5);

        verify(eventoRepository).findAll(esperado);
        assertThat(resultado.content()).isEmpty();
        assertThat(resultado.totalElements()).isZero();
    }

    @Test
    void deveListarFiltrandoApenasPorStatus() {
        Evento evento = criarEventoEntidade(2L, "Time A x Time B", "Basquete", dataPadrao, StatusEvento.ENCERRADO);
        Pageable esperado = PageRequest.of(0, 10, Sort.by(Sort.Direction.DESC, "id"));
        Page<Evento> pagina = new PageImpl<>(List.of(evento), esperado, 1);
        when(eventoRepository.findByStatus(StatusEvento.ENCERRADO, esperado)).thenReturn(pagina);

        PageDTO<EventoResponseDTO> resultado = eventoService.listar(StatusEvento.ENCERRADO, "   ", 0, 10);

        verify(eventoRepository).findByStatus(StatusEvento.ENCERRADO, esperado);
        assertThat(resultado.content()).hasSize(1);
        assertThat(resultado.content().get(0).status()).isEqualTo(StatusEvento.ENCERRADO);
    }

    @Test
    void deveListarFiltrandoApenasPorModalidadeComTrim() {
        Evento evento = criarEventoEntidade(3L, "Equipe 1 x Equipe 2", "Futebol", dataPadrao, StatusEvento.ABERTO);
        Pageable esperado = PageRequest.of(0, 10, Sort.by(Sort.Direction.DESC, "id"));
        Page<Evento> pagina = new PageImpl<>(List.of(evento), esperado, 1);
        when(eventoRepository.findByModalidadeContainingIgnoreCase("Futebol", esperado)).thenReturn(pagina);

        PageDTO<EventoResponseDTO> resultado = eventoService.listar(null, "  Futebol  ", 0, 10);

        verify(eventoRepository).findByModalidadeContainingIgnoreCase("Futebol", esperado);
        assertThat(resultado.content()).hasSize(1);
        assertThat(resultado.content().get(0).modalidade()).isEqualTo("Futebol");
    }

    @Test
    void deveListarFiltrandoPorStatusEModalidadeComTrim() {
        Evento evento = criarEventoEntidade(4L, "Brasil x Argentina", "Futebol", dataPadrao, StatusEvento.ABERTO);
        Pageable esperado = PageRequest.of(0, 10, Sort.by(Sort.Direction.DESC, "id"));
        Page<Evento> pagina = new PageImpl<>(List.of(evento), esperado, 1);
        when(eventoRepository.findByStatusAndModalidadeContainingIgnoreCase(
                StatusEvento.ABERTO, "futebol", esperado)).thenReturn(pagina);

        PageDTO<EventoResponseDTO> resultado = eventoService.listar(StatusEvento.ABERTO, " futebol ", 0, 10);

        verify(eventoRepository).findByStatusAndModalidadeContainingIgnoreCase(
                StatusEvento.ABERTO, "futebol", esperado);
        assertThat(resultado.content()).hasSize(1);
        assertThat(resultado.content().get(0).participantes()).isEqualTo("Brasil x Argentina");
    }

    @Test
    void deveBuscarPorIdQuandoExistir() {
        Evento evento = criarEventoEntidade(7L, "FURIA x MIBR", "Esports", dataPadrao, StatusEvento.ABERTO);
        when(eventoRepository.findById(7L)).thenReturn(Optional.of(evento));

        EventoResponseDTO resposta = eventoService.buscarPorId(7L);

        assertThat(resposta.id()).isEqualTo(7L);
        assertThat(resposta.participantes()).isEqualTo("FURIA x MIBR");
        assertThat(resposta.modalidade()).isEqualTo("Esports");
        assertThat(resposta.dataHoraInicio()).isEqualTo(dataPadrao);
        assertThat(resposta.status()).isEqualTo(StatusEvento.ABERTO);
    }

    @Test
    void deveLancarExcecaoAoBuscarPorIdInexistente() {
        when(eventoRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> eventoService.buscarPorId(999L))
                .isInstanceOf(RegistroNaoEncontradoException.class)
                .hasMessage("Registro não encontrado com o id: 999");
    }

    @Test
    void deveCriarEventoSempreComStatusAberto() {
        EventoRequestDTO request = new EventoRequestDTO("Time X x Time Y", "Vôlei", dataPadrao);
        when(eventoRepository.save(any(Evento.class))).thenAnswer(invocation -> {
            Evento salvo = invocation.getArgument(0);
            salvo.setId(15L);
            return salvo;
        });

        EventoResponseDTO resposta = eventoService.criar(request);

        ArgumentCaptor<Evento> captor = ArgumentCaptor.forClass(Evento.class);
        verify(eventoRepository).save(captor.capture());
        assertThat(captor.getValue().getStatus()).isEqualTo(StatusEvento.ABERTO);
        assertThat(resposta.id()).isEqualTo(15L);
        assertThat(resposta.status()).isEqualTo(StatusEvento.ABERTO);
        assertThat(resposta.participantes()).isEqualTo("Time X x Time Y");
        assertThat(resposta.modalidade()).isEqualTo("Vôlei");
        assertThat(resposta.dataHoraInicio()).isEqualTo(dataPadrao);
    }

    @Test
    void deveAtualizarApenasCamposEditaveisDeEventoAberto() {
        Evento existente = criarEventoEntidade(20L, "Antigo A x Antigo B", "Futebol", dataPadrao, StatusEvento.ABERTO);
        LocalDateTime novaData = dataPadrao.plusDays(3);
        EventoRequestDTO request = new EventoRequestDTO("Novo A x Novo B", "Basquete", novaData);

        when(eventoRepository.findById(20L)).thenReturn(Optional.of(existente));
        when(eventoRepository.save(any(Evento.class))).thenAnswer(invocation -> invocation.getArgument(0));

        EventoResponseDTO resposta = eventoService.atualizar(20L, request);

        verify(eventoRepository).save(existente);
        assertThat(resposta.id()).isEqualTo(20L);
        assertThat(resposta.participantes()).isEqualTo("Novo A x Novo B");
        assertThat(resposta.modalidade()).isEqualTo("Basquete");
        assertThat(resposta.dataHoraInicio()).isEqualTo(novaData);
        assertThat(resposta.status()).isEqualTo(StatusEvento.ABERTO);
    }

    @Test
    void deveLancarRegistroNaoEncontradoAoAtualizarIdInexistente() {
        EventoRequestDTO request = new EventoRequestDTO("Time A x Time B", "Futebol", dataPadrao);
        when(eventoRepository.findById(404L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> eventoService.atualizar(404L, request))
                .isInstanceOf(RegistroNaoEncontradoException.class)
                .hasMessage("Registro não encontrado com o id: 404");

        verify(eventoRepository, never()).save(any(Evento.class));
    }

    @ParameterizedTest
    @EnumSource(value = StatusEvento.class, names = {"ENCERRADO", "CANCELADO"})
    void deveLancarRegraNegocioAoAtualizarEventoNaoAberto(StatusEvento statusBloqueado) {
        Evento existente = criarEventoEntidade(21L, "Time A x Time B", "Tênis", dataPadrao, statusBloqueado);
        EventoRequestDTO request = new EventoRequestDTO("Editado", "Tênis", dataPadrao.plusDays(1));
        when(eventoRepository.findById(21L)).thenReturn(Optional.of(existente));

        assertThatThrownBy(() -> eventoService.atualizar(21L, request))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessage("Apenas eventos com status ABERTO podem ser editados");

        verify(eventoRepository, never()).save(any(Evento.class));
    }

    @Test
    void deveExcluirEventoAberto() {
        Evento existente = criarEventoEntidade(30L, "Equipe X x Equipe Y", "Boxe", dataPadrao, StatusEvento.ABERTO);
        when(eventoRepository.findById(30L)).thenReturn(Optional.of(existente));

        eventoService.excluir(30L);

        verify(eventoRepository).delete(existente);
    }

    @Test
    void deveLancarRegistroNaoEncontradoAoExcluirIdInexistente() {
        when(eventoRepository.findById(888L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> eventoService.excluir(888L))
                .isInstanceOf(RegistroNaoEncontradoException.class)
                .hasMessage("Registro não encontrado com o id: 888");

        verify(eventoRepository, never()).delete(any(Evento.class));
    }

    @ParameterizedTest
    @EnumSource(value = StatusEvento.class, names = {"ENCERRADO", "CANCELADO"})
    void deveLancarRegraNegocioAoExcluirEventoNaoAberto(StatusEvento statusBloqueado) {
        Evento existente = criarEventoEntidade(31L, "Equipe X x Equipe Y", "MMA", dataPadrao, statusBloqueado);
        when(eventoRepository.findById(31L)).thenReturn(Optional.of(existente));

        assertThatThrownBy(() -> eventoService.excluir(31L))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessage("Apenas eventos com status ABERTO podem ser excluídos");

        verify(eventoRepository, never()).delete(any(Evento.class));
    }

    private Evento criarEventoEntidade(
            Long id,
            String participantes,
            String modalidade,
            LocalDateTime dataHoraInicio,
            StatusEvento status) {
        Evento evento = new Evento(participantes, modalidade, dataHoraInicio, status);
        evento.setId(id);
        return evento;
    }
}
