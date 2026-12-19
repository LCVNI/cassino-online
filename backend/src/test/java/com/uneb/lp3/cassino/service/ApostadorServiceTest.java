package com.uneb.lp3.cassino.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.uneb.lp3.cassino.dto.ApostadorRequestDTO;
import com.uneb.lp3.cassino.dto.ApostadorResponseDTO;
import com.uneb.lp3.cassino.dto.LimiteDiarioRequestDTO;
import com.uneb.lp3.cassino.dto.PageDTO;
import com.uneb.lp3.cassino.dto.mapper.ApostadorMapper;
import com.uneb.lp3.cassino.enums.Role;
import com.uneb.lp3.cassino.exception.DadoInvalidoException;
import com.uneb.lp3.cassino.exception.RegistroNaoEncontradoException;
import com.uneb.lp3.cassino.exception.RegraNegocioException;
import com.uneb.lp3.cassino.model.Apostador;
import com.uneb.lp3.cassino.model.AppUser;
import com.uneb.lp3.cassino.repository.ApostadorRepository;
import com.uneb.lp3.cassino.repository.AppUserRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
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
class ApostadorServiceTest {

    @Mock
    private ApostadorRepository apostadorRepository;

    @Mock
    private VerificadorDependenciasApostador verificadorDependenciasApostador;

    @Mock
    private AppUserRepository appUserRepository;

    private Clock clockFixo;
    private ApostadorService apostadorService;

    @BeforeEach
    void configurar() {
        clockFixo = Clock.fixed(Instant.parse("2026-12-17T12:00:00Z"), ZoneOffset.UTC);
        apostadorService = new ApostadorService(
                apostadorRepository,
                new ApostadorMapper(),
                verificadorDependenciasApostador,
                appUserRepository,
                clockFixo
        );
    }

    @Test
    void deveListarSemFiltroComOrdenacaoPadraoPorIdAsc() {
        Apostador apostador = criarApostadorEntidade(
                1L, "Maria Silva", "maria@cassino.com", LocalDate.of(1995, 5, 10), new BigDecimal("0.00"), 0L);
        Pageable esperado = PageRequest.of(0, 10, Sort.by(Sort.Direction.ASC, "id"));
        Page<Apostador> pagina = new PageImpl<>(List.of(apostador), esperado, 1);
        when(apostadorRepository.findAll(esperado)).thenReturn(pagina);

        PageDTO<ApostadorResponseDTO> resultado = apostadorService.listar(null, 0, 10);

        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(apostadorRepository).findAll(captor.capture());
        assertThat(captor.getValue().getSort()).isEqualTo(Sort.by(Sort.Direction.ASC, "id"));
        assertThat(resultado.content()).hasSize(1);
        assertThat(resultado.content().get(0).id()).isEqualTo(1L);
        assertThat(resultado.totalElements()).isEqualTo(1L);
        assertThat(resultado.totalPages()).isEqualTo(1);
    }

    @Test
    void deveListarTratandoNomeEmBrancoComoNulo() {
        Pageable esperado = PageRequest.of(1, 5, Sort.by(Sort.Direction.ASC, "id"));
        Page<Apostador> pagina = new PageImpl<>(List.of(), esperado, 0);
        when(apostadorRepository.findAll(esperado)).thenReturn(pagina);

        PageDTO<ApostadorResponseDTO> resultado = apostadorService.listar("   ", 1, 5);

        verify(apostadorRepository).findAll(esperado);
        assertThat(resultado.content()).isEmpty();
        assertThat(resultado.totalElements()).isZero();
    }

    @Test
    void deveListarFiltrandoPorNomeComTrim() {
        Apostador apostador = criarApostadorEntidade(
                2L, "João Santos", "joao@cassino.com", LocalDate.of(1990, 8, 20), new BigDecimal("25.00"), 1L);
        Pageable esperado = PageRequest.of(0, 10, Sort.by(Sort.Direction.ASC, "id"));
        Page<Apostador> pagina = new PageImpl<>(List.of(apostador), esperado, 1);
        when(apostadorRepository.findByNomeContainingIgnoreCase("João", esperado)).thenReturn(pagina);

        PageDTO<ApostadorResponseDTO> resultado = apostadorService.listar("  João  ", 0, 10);

        verify(apostadorRepository).findByNomeContainingIgnoreCase("João", esperado);
        assertThat(resultado.content()).hasSize(1);
        assertThat(resultado.content().get(0).nome()).isEqualTo("João Santos");
    }

    @Test
    void deveBuscarPorIdQuandoExistir() {
        Apostador apostador = criarApostadorEntidade(
                7L, "Carlos Souza", "carlos@cassino.com", LocalDate.of(1998, 3, 15), new BigDecimal("100.00"), 0L);
        when(apostadorRepository.findById(7L)).thenReturn(Optional.of(apostador));

        ApostadorResponseDTO resposta = apostadorService.buscarPorId(7L);

        assertThat(resposta.id()).isEqualTo(7L);
        assertThat(resposta.nome()).isEqualTo("Carlos Souza");
        assertThat(resposta.email()).isEqualTo("carlos@cassino.com");
        assertThat(resposta.dataNascimento()).isEqualTo(LocalDate.of(1998, 3, 15));
        assertThat(resposta.saldo()).isEqualByComparingTo("100.00");
    }

    @Test
    void deveLancarExcecaoAoBuscarPorIdInexistente() {
        when(apostadorRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> apostadorService.buscarPorId(999L))
                .isInstanceOf(RegistroNaoEncontradoException.class)
                .hasMessage("Registro não encontrado com o id: 999");
    }

    @Test
    void deveCriarApostadorComSaldoInicialZeroENormalizacaoDeDados() {
        LocalDate nascimento = LocalDate.now(clockFixo).minusYears(25);
        ApostadorRequestDTO request = new ApostadorRequestDTO(
                "  Ana Paula  ", "  ANA.PAULA@CASSINO.COM  ", nascimento);
        when(apostadorRepository.existsByEmailIgnoreCase("ana.paula@cassino.com")).thenReturn(false);
        when(apostadorRepository.save(any(Apostador.class))).thenAnswer(invocation -> {
            Apostador salvo = invocation.getArgument(0);
            assertThat(salvo.getVersao()).isNull();
            salvo.setId(15L);
            salvo.setVersao(0L);
            return salvo;
        });

        ApostadorResponseDTO resposta = apostadorService.criar(request);

        ArgumentCaptor<Apostador> captor = ArgumentCaptor.forClass(Apostador.class);
        verify(apostadorRepository).save(captor.capture());
        assertThat(captor.getValue().getNome()).isEqualTo("Ana Paula");
        assertThat(captor.getValue().getEmail()).isEqualTo("ana.paula@cassino.com");
        assertThat(captor.getValue().getSaldo()).isEqualByComparingTo("0.00");
        assertThat(captor.getValue().getSaldo().scale()).isEqualTo(2);

        assertThat(resposta.id()).isEqualTo(15L);
        assertThat(resposta.nome()).isEqualTo("Ana Paula");
        assertThat(resposta.email()).isEqualTo("ana.paula@cassino.com");
        assertThat(resposta.dataNascimento()).isEqualTo(nascimento);
        assertThat(resposta.saldo()).isEqualByComparingTo("0.00");
    }

    @Test
    void deveCriarApostadorQueCompletaDezoitoAnosNaDataAtual() {
        LocalDate aniversario18AnosHoje = LocalDate.now(clockFixo).minusYears(18);
        ApostadorRequestDTO request = new ApostadorRequestDTO(
                "Lucas Lima", "lucas@cassino.com", aniversario18AnosHoje);
        when(apostadorRepository.existsByEmailIgnoreCase("lucas@cassino.com")).thenReturn(false);
        when(apostadorRepository.save(any(Apostador.class))).thenAnswer(invocation -> {
            Apostador salvo = invocation.getArgument(0);
            salvo.setId(16L);
            return salvo;
        });

        ApostadorResponseDTO resposta = apostadorService.criar(request);

        verify(apostadorRepository).save(any(Apostador.class));
        assertThat(resposta.id()).isEqualTo(16L);
        assertThat(resposta.dataNascimento()).isEqualTo(aniversario18AnosHoje);
        assertThat(resposta.saldo()).isEqualByComparingTo("0.00");
    }

    @Test
    void deveLancarRegraNegocioAoCriarApostadorMenorDeDezoitoAnos() {
        LocalDate faltaUmDiaPara18 = LocalDate.now(clockFixo).minusYears(18).plusDays(1);
        ApostadorRequestDTO request = new ApostadorRequestDTO(
                "Menor Idade", "menor@cassino.com", faltaUmDiaPara18);

        assertThatThrownBy(() -> apostadorService.criar(request))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessage("É necessário ter 18 anos ou mais para se cadastrar");

        verify(apostadorRepository, never()).existsByEmailIgnoreCase(anyString());
        verify(apostadorRepository, never()).save(any(Apostador.class));
    }

    @Test
    void deveLancarRegraNegocioAoCriarComEmailDuplicado() {
        ApostadorRequestDTO request = new ApostadorRequestDTO(
                "Maria Silva", "  MARIA@CASSINO.COM ", LocalDate.now(clockFixo).minusYears(20));
        when(apostadorRepository.existsByEmailIgnoreCase("maria@cassino.com")).thenReturn(true);

        assertThatThrownBy(() -> apostadorService.criar(request))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessage("E-mail já cadastrado");

        verify(apostadorRepository, never()).save(any(Apostador.class));
    }

    @Test
    void deveAtualizarPreservandoIdSaldoEVersao() {
        LocalDate novaData = LocalDate.now(clockFixo).minusYears(18);
        Apostador existente = criarApostadorEntidade(
                20L, "Nome Antigo", "antigo@cassino.com", LocalDate.of(1992, 1, 10), new BigDecimal("250.75"), 3L);
        ApostadorRequestDTO request = new ApostadorRequestDTO(
                "  Nome Novo  ", "  NOVO@CASSINO.COM  ", novaData);

        when(apostadorRepository.findById(20L)).thenReturn(Optional.of(existente));
        when(apostadorRepository.existsByEmailIgnoreCaseAndIdNot("novo@cassino.com", 20L)).thenReturn(false);
        when(apostadorRepository.save(any(Apostador.class))).thenAnswer(invocation -> invocation.getArgument(0));

        ApostadorResponseDTO resposta = apostadorService.atualizar(20L, request);

        verify(apostadorRepository).save(existente);
        assertThat(existente.getId()).isEqualTo(20L);
        assertThat(existente.getSaldo()).isEqualByComparingTo("250.75");
        assertThat(existente.getVersao()).isEqualTo(3L);
        assertThat(resposta.id()).isEqualTo(20L);
        assertThat(resposta.nome()).isEqualTo("Nome Novo");
        assertThat(resposta.email()).isEqualTo("novo@cassino.com");
        assertThat(resposta.dataNascimento()).isEqualTo(novaData);
        assertThat(resposta.saldo()).isEqualByComparingTo("250.75");
        assertThat(resposta.limiteDiario()).isNull();
    }

    @Test
    void deveDefinirLimiteDiarioNormalizandoDuasCasasDecimais() {
        Apostador existente = criarApostadorEntidade(
                40L, "Renata Lima", "renata@cassino.com", LocalDate.of(1995, 2, 10), new BigDecimal("100.00"), 1L);
        when(apostadorRepository.findById(40L)).thenReturn(Optional.of(existente));
        when(apostadorRepository.save(any(Apostador.class))).thenAnswer(invocation -> invocation.getArgument(0));

        ApostadorResponseDTO resposta = apostadorService.definirLimiteDiario(
                40L, new LimiteDiarioRequestDTO(new BigDecimal("350")));

        verify(apostadorRepository).save(existente);
        assertThat(existente.getLimiteDiario()).isEqualByComparingTo("350.00");
        assertThat(existente.getLimiteDiario().scale()).isEqualTo(2);
        assertThat(resposta.limiteDiario()).isEqualByComparingTo("350.00");
        assertThat(resposta.limiteDiario().scale()).isEqualTo(2);
    }

    @Test
    void deveRemoverLimiteDiarioQuandoValorForNulo() {
        Apostador existente = criarApostadorEntidade(
                41L, "Renata Lima", "renata@cassino.com", LocalDate.of(1995, 2, 10), new BigDecimal("100.00"), 1L);
        existente.setLimiteDiario(new BigDecimal("200.00"));
        when(apostadorRepository.findById(41L)).thenReturn(Optional.of(existente));
        when(apostadorRepository.save(any(Apostador.class))).thenAnswer(invocation -> invocation.getArgument(0));

        ApostadorResponseDTO resposta = apostadorService.definirLimiteDiario(41L, new LimiteDiarioRequestDTO(null));

        verify(apostadorRepository).save(existente);
        assertThat(existente.getLimiteDiario()).isNull();
        assertThat(resposta.limiteDiario()).isNull();
    }

    @Test
    void deveLancarRegistroNaoEncontradoAoDefinirLimiteDeApostadorInexistente() {
        when(apostadorRepository.findById(404L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> apostadorService.definirLimiteDiario(
                404L, new LimiteDiarioRequestDTO(new BigDecimal("100.00"))))
                .isInstanceOf(RegistroNaoEncontradoException.class)
                .hasMessage("Registro não encontrado com o id: 404");

        verify(apostadorRepository, never()).save(any(Apostador.class));
    }

    @Test
    void deveLancarDadoInvalidoAoDefinirLimiteDiarioInvalido() {
        assertThatThrownBy(() -> apostadorService.definirLimiteDiario(40L, null))
                .isInstanceOf(DadoInvalidoException.class)
                .hasMessage("Os dados do limite diário são obrigatórios");

        assertThatThrownBy(() -> apostadorService.definirLimiteDiario(
                40L, new LimiteDiarioRequestDTO(new BigDecimal("0.00"))))
                .isInstanceOf(DadoInvalidoException.class)
                .hasMessage("O limite diário deve ser maior que zero");

        assertThatThrownBy(() -> apostadorService.definirLimiteDiario(
                40L, new LimiteDiarioRequestDTO(new BigDecimal("-50.00"))))
                .isInstanceOf(DadoInvalidoException.class)
                .hasMessage("O limite diário deve ser maior que zero");

        assertThatThrownBy(() -> apostadorService.definirLimiteDiario(
                40L, new LimiteDiarioRequestDTO(new BigDecimal("10.123"))))
                .isInstanceOf(DadoInvalidoException.class)
                .hasMessage("O limite diário deve ter no máximo 2 casas decimais");

        verify(apostadorRepository, never()).findById(anyLong());
        verify(apostadorRepository, never()).save(any(Apostador.class));
    }

    @Test
    void deveLancarRegistroNaoEncontradoAoAtualizarIdInexistente() {
        ApostadorRequestDTO request = new ApostadorRequestDTO(
                "Alguém", "alguem@cassino.com", LocalDate.now(clockFixo).minusYears(22));
        when(apostadorRepository.findById(404L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> apostadorService.atualizar(404L, request))
                .isInstanceOf(RegistroNaoEncontradoException.class)
                .hasMessage("Registro não encontrado com o id: 404");

        verify(apostadorRepository, never()).save(any(Apostador.class));
    }

    @Test
    void deveLancarRegraNegocioAoAtualizarParaIdadeMenorQueDezoitoAnos() {
        Apostador existente = criarApostadorEntidade(
                21L, "Pedro", "pedro@cassino.com", LocalDate.of(2000, 1, 1), new BigDecimal("0.00"), 0L);
        LocalDate faltaUmDiaPara18 = LocalDate.now(clockFixo).minusYears(18).plusDays(1);
        ApostadorRequestDTO request = new ApostadorRequestDTO("Pedro", "pedro@cassino.com", faltaUmDiaPara18);
        when(apostadorRepository.findById(21L)).thenReturn(Optional.of(existente));

        assertThatThrownBy(() -> apostadorService.atualizar(21L, request))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessage("É necessário ter 18 anos ou mais para se cadastrar");

        verify(apostadorRepository, never()).save(any(Apostador.class));
    }

    @Test
    void deveLancarRegraNegocioAoAtualizarComEmailDeOutroApostador() {
        Apostador existente = criarApostadorEntidade(
                22L, "Pedro", "pedro@cassino.com", LocalDate.of(2000, 1, 1), new BigDecimal("0.00"), 0L);
        ApostadorRequestDTO request = new ApostadorRequestDTO(
                "Pedro", "  OUTRO@CASSINO.COM ", LocalDate.of(2000, 1, 1));
        when(apostadorRepository.findById(22L)).thenReturn(Optional.of(existente));
        when(apostadorRepository.existsByEmailIgnoreCaseAndIdNot("outro@cassino.com", 22L)).thenReturn(true);

        assertThatThrownBy(() -> apostadorService.atualizar(22L, request))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessage("E-mail já cadastrado");

        verify(apostadorRepository, never()).save(any(Apostador.class));
    }

    @Test
    void deveExcluirFisicamenteQuandoNaoHouverDependentes() {
        Apostador existente = criarApostadorEntidade(
                30L, "Marcos", "marcos@cassino.com", LocalDate.of(1994, 6, 12), new BigDecimal("0.00"), 0L);
        when(apostadorRepository.findById(30L)).thenReturn(Optional.of(existente));
        when(verificadorDependenciasApostador.possuiDependencias(30L)).thenReturn(false);
        when(appUserRepository.findByApostadorId(30L)).thenReturn(Optional.empty());

        apostadorService.excluir(30L);

        verify(verificadorDependenciasApostador).possuiDependencias(30L);
        verify(appUserRepository).findByApostadorId(30L);
        verify(appUserRepository, never()).delete(any(AppUser.class));
        verify(apostadorRepository).delete(existente);
    }

    @Test
    void deveExcluirAppUserVinculadoAntesDeExcluirApostador() {
        Apostador existente = criarApostadorEntidade(
                32L, "Beatriz", "beatriz@cassino.com", LocalDate.of(1993, 4, 18), new BigDecimal("0.00"), 0L);
        AppUser usuarioVinculado = new AppUser("beatriz@cassino.com", "hash", Role.USER, existente);
        usuarioVinculado.setId(99L);
        when(apostadorRepository.findById(32L)).thenReturn(Optional.of(existente));
        when(verificadorDependenciasApostador.possuiDependencias(32L)).thenReturn(false);
        when(appUserRepository.findByApostadorId(32L)).thenReturn(Optional.of(usuarioVinculado));

        apostadorService.excluir(32L);

        verify(appUserRepository).delete(usuarioVinculado);
        verify(apostadorRepository).delete(existente);
    }

    @Test
    void deveLancarRegistroNaoEncontradoAoExcluirIdInexistente() {
        when(apostadorRepository.findById(888L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> apostadorService.excluir(888L))
                .isInstanceOf(RegistroNaoEncontradoException.class)
                .hasMessage("Registro não encontrado com o id: 888");

        verify(verificadorDependenciasApostador, never()).possuiDependencias(anyLong());
        verify(appUserRepository, never()).findByApostadorId(anyLong());
        verify(apostadorRepository, never()).delete(any(Apostador.class));
    }

    @Test
    void deveBloquearExclusaoQuandoHouverDependentesVinculados() {
        Apostador existente = criarApostadorEntidade(
                31L, "Juliana", "juliana@cassino.com", LocalDate.of(1991, 9, 25), new BigDecimal("50.00"), 1L);
        when(apostadorRepository.findById(31L)).thenReturn(Optional.of(existente));
        when(verificadorDependenciasApostador.possuiDependencias(31L)).thenReturn(true);

        assertThatThrownBy(() -> apostadorService.excluir(31L))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessage("Não é possível excluir um apostador que possui apostas ou transações vinculadas");

        verify(appUserRepository, never()).findByApostadorId(anyLong());
        verify(apostadorRepository, never()).delete(any(Apostador.class));
    }

    private Apostador criarApostadorEntidade(
            Long id,
            String nome,
            String email,
            LocalDate dataNascimento,
            BigDecimal saldo,
            Long versao) {
        Apostador apostador = new Apostador(nome, email, dataNascimento, saldo);
        apostador.setId(id);
        apostador.setVersao(versao);
        return apostador;
    }
}
