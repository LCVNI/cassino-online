package com.uneb.lp3.cassino.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.reset;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.uneb.lp3.cassino.dto.ApostaRequestDTO;
import com.uneb.lp3.cassino.dto.ApostaResponseDTO;
import com.uneb.lp3.cassino.dto.AuthUserResponseDTO;
import com.uneb.lp3.cassino.dto.CsrfResponseDTO;
import com.uneb.lp3.cassino.dto.OpcaoApostaRequestDTO;
import com.uneb.lp3.cassino.dto.OpcaoApostaResponseDTO;
import com.uneb.lp3.cassino.enums.Role;
import com.uneb.lp3.cassino.enums.StatusAposta;
import com.uneb.lp3.cassino.enums.StatusEvento;
import com.uneb.lp3.cassino.enums.TipoTransacao;
import com.uneb.lp3.cassino.model.Aposta;
import com.uneb.lp3.cassino.model.Apostador;
import com.uneb.lp3.cassino.model.AppUser;
import com.uneb.lp3.cassino.model.Evento;
import com.uneb.lp3.cassino.model.OpcaoAposta;
import com.uneb.lp3.cassino.model.Transacao;
import com.uneb.lp3.cassino.repository.ApostaRepository;
import com.uneb.lp3.cassino.repository.ApostadorRepository;
import com.uneb.lp3.cassino.repository.AppUserRepository;
import com.uneb.lp3.cassino.repository.EventoRepository;
import com.uneb.lp3.cassino.repository.OpcaoApostaRepository;
import com.uneb.lp3.cassino.repository.TransacaoRepository;
import com.uneb.lp3.cassino.service.CarteiraService;
import jakarta.servlet.http.Cookie;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest
@AutoConfigureMockMvc
class ApostaControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoSpyBean
    private ApostadorRepository apostadorRepository;

    @Autowired
    private AppUserRepository appUserRepository;

    @Autowired
    private EventoRepository eventoRepository;

    @Autowired
    private OpcaoApostaRepository opcaoApostaRepository;

    @Autowired
    private ApostaRepository apostaRepository;

    @Autowired
    private TransacaoRepository transacaoRepository;

    @Autowired
    private CarteiraService carteiraService;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private final List<Long> apostadoresCriados = new ArrayList<>();
    private final List<Long> eventosCriados = new ArrayList<>();
    private final List<Long> opcoesCriadas = new ArrayList<>();
    private final List<Long> apostasCriadas = new ArrayList<>();

    @AfterEach
    void limparFixtures() {
        reset(apostadorRepository);

        if (!apostasCriadas.isEmpty()) {
            apostaRepository.deleteAll(apostaRepository.findAllById(apostasCriadas));
            apostasCriadas.clear();
        }
        if (!apostadoresCriados.isEmpty()) {
            for (Long apostadorId : apostadoresCriados) {
                List<Aposta> apostasRestantes = apostaRepository.findAll().stream()
                        .filter(a -> a.getApostador() != null && apostadorId.equals(a.getApostador().getId()))
                        .toList();
                if (!apostasRestantes.isEmpty()) {
                    apostaRepository.deleteAll(apostasRestantes);
                }

                List<Transacao> transacoesRestantes = transacaoRepository.findAll().stream()
                        .filter(t -> t.getApostador() != null && apostadorId.equals(t.getApostador().getId()))
                        .toList();
                if (!transacoesRestantes.isEmpty()) {
                    transacaoRepository.deleteAll(transacoesRestantes);
                }

                appUserRepository.findByApostadorId(apostadorId).ifPresent(appUserRepository::delete);
            }
            apostadorRepository.deleteAll(apostadorRepository.findAllById(apostadoresCriados));
            apostadoresCriados.clear();
        }
        if (!opcoesCriadas.isEmpty()) {
            opcaoApostaRepository.deleteAll(opcaoApostaRepository.findAllById(opcoesCriadas));
            opcoesCriadas.clear();
        }
        if (!eventosCriados.isEmpty()) {
            eventoRepository.deleteAll(eventoRepository.findAllById(eventosCriados));
            eventosCriados.clear();
        }
    }

    @Test
    void deveRetornar401SemAutenticacaoE403SemCsrfOuComPerfilAdmin() throws Exception {
        Evento evento = criarEventoNoBanco(StatusEvento.ABERTO, LocalDateTime.now().plusDays(2));
        OpcaoAposta opcao = criarOpcaoNoBanco(evento, "Vitória Casa", new BigDecimal("2.10"));
        String body = """
                { "opcaoId": %d, "valor": 20.00 }
                """.formatted(opcao.getId());

        CsrfState csrfAnonimo = obterCsrf(null);
        mockMvc.perform(post("/api/apostas")
                        .cookie(csrfAnonimo.cookie())
                        .header(csrfAnonimo.headerName(), csrfAnonimo.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status", is(401)))
                .andExpect(jsonPath("$.mensagem", is("Autenticação necessária")))
                .andExpect(jsonPath("$.campos", empty()));

        ApostadorFixture user = criarApostadorComUsuario("authuser", new BigDecimal("100.00"));
        SessaoAutenticada sessaoUser = autenticar(user.email(), "aposta123");
        mockMvc.perform(post("/api/apostas")
                        .session(sessaoUser.session())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status", is(403)))
                .andExpect(jsonPath("$.mensagem", is("Acesso negado")));

        SessaoAutenticada sessaoAdmin = autenticar("admin", "admin123");
        mockMvc.perform(comAutenticacaoECsrf(post("/api/apostas"), sessaoAdmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status", is(403)))
                .andExpect(jsonPath("$.mensagem", is("Acesso negado")));
    }

    @Test
    void deveRegistrarApostaValidaDebitarSaldoGravarTransacaoEManterOddRegistradaAposAlteracaoDaOpcao()
            throws Exception {
        ApostadorFixture fixture = criarApostadorComUsuario("valida", new BigDecimal("150.00"));
        Evento evento = criarEventoNoBanco(StatusEvento.ABERTO, LocalDateTime.now().plusDays(3));
        OpcaoAposta opcao = criarOpcaoNoBanco(evento, "Vitória Bahia", new BigDecimal("2.35"));
        SessaoAutenticada sessaoUser = autenticar(fixture.email(), "aposta123");

        // RNF27: campos controlados pelo sistema no payload devem ser ignorados
        // 10.50 * 2.35 = 24.675 -> HALF_UP = 24.68
        String payloadComCamposProtegidos = """
                {
                  "id": 888888,
                  "apostadorId": 999999,
                  "opcaoId": %d,
                  "valor": 10.5,
                  "oddRegistrada": 99.99,
                  "premio": 5000.00,
                  "status": "GANHA",
                  "dataHora": "2020-01-01T00:00:00"
                }
                """.formatted(opcao.getId());

        MvcResult result = mockMvc.perform(comAutenticacaoECsrf(post("/api/apostas"), sessaoUser)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payloadComCamposProtegidos))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id", notNullValue()))
                .andExpect(jsonPath("$.apostadorId", is(fixture.apostador().getId().intValue())))
                .andExpect(jsonPath("$.eventoId", is(evento.getId().intValue())))
                .andExpect(jsonPath("$.opcaoId", is(opcao.getId().intValue())))
                .andExpect(jsonPath("$.eventoParticipantes", is(evento.getParticipantes())))
                .andExpect(jsonPath("$.opcaoDescricao", is("Vitória Bahia")))
                .andExpect(jsonPath("$.premio", nullValue()))
                .andExpect(jsonPath("$.status", is("PENDENTE")))
                .andExpect(jsonPath("$.dataHora", notNullValue()))
                .andExpect(jsonPath("$.multipla", is(false)))
                .andExpect(jsonPath("$.selecoes", empty()))
                .andReturn();

        ApostaResponseDTO criada = objectMapper.readValue(
                result.getResponse().getContentAsString(), ApostaResponseDTO.class);
        apostasCriadas.add(criada.id());

        assertThat(criada.id()).isNotEqualTo(888888L);
        assertThat(criada.apostadorId()).isEqualTo(fixture.apostador().getId());
        assertThat(criada.valor()).isEqualByComparingTo("10.50");
        assertThat(criada.valor().scale()).isEqualTo(2);
        assertThat(criada.oddRegistrada()).isEqualByComparingTo("2.35");
        assertThat(criada.oddRegistrada().scale()).isEqualTo(2);
        assertThat(criada.retornoPotencial()).isEqualByComparingTo("24.68");
        assertThat(criada.retornoPotencial().scale()).isEqualTo(2);
        assertThat(criada.premio()).isNull();
        assertThat(criada.status()).isEqualTo(StatusAposta.PENDENTE);
        assertThat(criada.multipla()).isFalse();
        assertThat(criada.selecoes()).isEmpty();

        Apostador apostadorAtualizado = apostadorRepository.findById(fixture.apostador().getId()).orElseThrow();
        assertThat(apostadorAtualizado.getSaldo()).isEqualByComparingTo("139.50");

        List<Transacao> transacoes = transacaoRepository.buscarExtrato(
                        fixture.apostador().getId(), TipoTransacao.APOSTA, null, null,
                        org.springframework.data.domain.Pageable.unpaged())
                .getContent();
        assertThat(transacoes).hasSize(1);
        Transacao transacao = transacoes.get(0);
        assertThat(transacao.getTipo()).isEqualTo(TipoTransacao.APOSTA);
        assertThat(transacao.getValor()).isEqualByComparingTo("10.50");
        assertThat(transacao.getSaldoApos()).isEqualByComparingTo("139.50");
        assertThat(transacao.getApostaId()).isEqualTo(criada.id());

        // Alterar a odd da opção posteriormente não pode modificar oddRegistrada de aposta já registrada
        SessaoAutenticada sessaoAdmin = autenticar("admin", "admin123");
        OpcaoApostaRequestDTO novaOdd = new OpcaoApostaRequestDTO("Vitória Bahia", new BigDecimal("5.00"));
        MvcResult oddResult = mockMvc.perform(comAutenticacaoECsrf(put("/api/opcoes/{id}", opcao.getId()), sessaoAdmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(novaOdd)))
                .andExpect(status().isOk())
                .andReturn();
        OpcaoApostaResponseDTO opcaoAtualizada = objectMapper.readValue(
                oddResult.getResponse().getContentAsString(), OpcaoApostaResponseDTO.class);
        assertThat(opcaoAtualizada.odd()).isEqualByComparingTo("5.00");

        Aposta apostaPersistida = apostaRepository.findById(criada.id()).orElseThrow();
        assertThat(apostaPersistida.getOddRegistrada()).isEqualByComparingTo("2.35");
        assertThat(apostaPersistida.getStatus()).isEqualTo(StatusAposta.PENDENTE);
        assertThat(apostaPersistida.getPremio()).isNull();
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "0.50", "1.001", "1000.01", "null"})
    void deveRetornar400ParaValoresDeApostaInvalidos(String valorJson) throws Exception {
        ApostadorFixture fixture = criarApostadorComUsuario("val400", new BigDecimal("500.00"));
        Evento evento = criarEventoNoBanco(StatusEvento.ABERTO, LocalDateTime.now().plusDays(2));
        OpcaoAposta opcao = criarOpcaoNoBanco(evento, "Empate", new BigDecimal("3.00"));
        SessaoAutenticada sessaoUser = autenticar(fixture.email(), "aposta123");

        String body = """
                { "opcaoId": %d, "valor": %s }
                """.formatted(opcao.getId(), valorJson);

        mockMvc.perform(comAutenticacaoECsrf(post("/api/apostas"), sessaoUser)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)))
                .andExpect(jsonPath("$.mensagem", is("Erro de validação nos dados enviados")))
                .andExpect(jsonPath("$.campos[*].campo", hasItem("valor")));

        assertThat(apostadorRepository.findById(fixture.apostador().getId()).orElseThrow().getSaldo())
                .isEqualByComparingTo("500.00");
        assertThat(apostaRepository.existsByApostadorId(fixture.apostador().getId())).isFalse();
    }

    @ParameterizedTest
    @MethodSource("opcoesInvalidasJson")
    void deveRetornar400ParaOpcaoIdInvalidoOuJsonMalformado(String payloadJson, String campoEsperado)
            throws Exception {
        ApostadorFixture fixture = criarApostadorComUsuario("op400", new BigDecimal("100.00"));
        SessaoAutenticada sessaoUser = autenticar(fixture.email(), "aposta123");

        var actions = mockMvc.perform(comAutenticacaoECsrf(post("/api/apostas"), sessaoUser)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payloadJson))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)));

        if (campoEsperado != null) {
            actions.andExpect(jsonPath("$.mensagem", is("Erro de validação nos dados enviados")))
                    .andExpect(jsonPath("$.campos[*].campo", hasItem(campoEsperado)));
        } else {
            actions.andExpect(jsonPath("$.mensagem", is("Corpo da requisição inválido ou malformado")))
                    .andExpect(jsonPath("$.campos", empty()));
        }
    }

    @Test
    void deveRetornar404QuandoOpcaoNaoExistir() throws Exception {
        ApostadorFixture fixture = criarApostadorComUsuario("op404", new BigDecimal("100.00"));
        SessaoAutenticada sessaoUser = autenticar(fixture.email(), "aposta123");

        mockMvc.perform(comAutenticacaoECsrf(post("/api/apostas"), sessaoUser)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ApostaRequestDTO(999999L, new BigDecimal("10.00")))))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status", is(404)))
                .andExpect(jsonPath("$.mensagem", is("Registro não encontrado com o id: 999999")))
                .andExpect(jsonPath("$.campos", empty()));

        assertThat(apostadorRepository.findById(fixture.apostador().getId()).orElseThrow().getSaldo())
                .isEqualByComparingTo("100.00");
    }

    @Test
    void deveRetornar409QuandoSaldoForInsuficienteSemAlterarSaldoOuPersistir() throws Exception {
        ApostadorFixture fixture = criarApostadorComUsuario("saldo409", new BigDecimal("49.99"));
        Evento evento = criarEventoNoBanco(StatusEvento.ABERTO, LocalDateTime.now().plusDays(1));
        OpcaoAposta opcao = criarOpcaoNoBanco(evento, "Vitória Visitante", new BigDecimal("2.50"));
        SessaoAutenticada sessaoUser = autenticar(fixture.email(), "aposta123");

        mockMvc.perform(comAutenticacaoECsrf(post("/api/apostas"), sessaoUser)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new ApostaRequestDTO(opcao.getId(), new BigDecimal("50.00")))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status", is(409)))
                .andExpect(jsonPath("$.mensagem", is("Saldo insuficiente para realizar a aposta")))
                .andExpect(jsonPath("$.campos", empty()));

        assertThat(apostadorRepository.findById(fixture.apostador().getId()).orElseThrow().getSaldo())
                .isEqualByComparingTo("49.99");
        assertThat(apostaRepository.existsByApostadorId(fixture.apostador().getId())).isFalse();
        assertThat(transacaoRepository.existsByApostadorId(fixture.apostador().getId())).isFalse();
    }

    @ParameterizedTest
    @EnumSource(value = StatusEvento.class, names = {"ENCERRADO", "CANCELADO"})
    void deveRetornar409QuandoEventoEstiverEncerradoOuCancelado(StatusEvento statusBloqueado) throws Exception {
        ApostadorFixture fixture = criarApostadorComUsuario("ev409", new BigDecimal("100.00"));
        Evento evento = criarEventoNoBanco(statusBloqueado, LocalDateTime.now().plusDays(2));
        OpcaoAposta opcao = criarOpcaoNoBanco(evento, "Empate", new BigDecimal("3.10"));
        SessaoAutenticada sessaoUser = autenticar(fixture.email(), "aposta123");

        mockMvc.perform(comAutenticacaoECsrf(post("/api/apostas"), sessaoUser)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new ApostaRequestDTO(opcao.getId(), new BigDecimal("25.00")))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status", is(409)))
                .andExpect(jsonPath("$.mensagem", is("Não é possível apostar em um evento que não está aberto")))
                .andExpect(jsonPath("$.campos", empty()));

        assertThat(apostadorRepository.findById(fixture.apostador().getId()).orElseThrow().getSaldo())
                .isEqualByComparingTo("100.00");
        assertThat(apostaRepository.existsByApostadorId(fixture.apostador().getId())).isFalse();
    }

    @Test
    void deveRetornar409QuandoEventoJaTiverIniciado() throws Exception {
        ApostadorFixture fixture = criarApostadorComUsuario("inic409", new BigDecimal("100.00"));
        Evento eventoIniciado = criarEventoNoBanco(StatusEvento.ABERTO, LocalDateTime.now().minusMinutes(5));
        OpcaoAposta opcao = criarOpcaoNoBanco(eventoIniciado, "Vitória Casa", new BigDecimal("1.90"));
        SessaoAutenticada sessaoUser = autenticar(fixture.email(), "aposta123");

        mockMvc.perform(comAutenticacaoECsrf(post("/api/apostas"), sessaoUser)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new ApostaRequestDTO(opcao.getId(), new BigDecimal("20.00")))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status", is(409)))
                .andExpect(jsonPath("$.mensagem", is("Não é possível apostar em um evento que já iniciou")))
                .andExpect(jsonPath("$.campos", empty()));

        assertThat(apostadorRepository.findById(fixture.apostador().getId()).orElseThrow().getSaldo())
                .isEqualByComparingTo("100.00");
        assertThat(apostaRepository.existsByApostadorId(fixture.apostador().getId())).isFalse();
    }

    @Test
    void deveBloquearExclusaoDeOpcaoEApostadorCom409QuandoHouverApostaVinculada() throws Exception {
        ApostadorFixture fixture = criarApostadorComUsuario("del409", new BigDecimal("100.00"));
        Evento evento = criarEventoNoBanco(StatusEvento.ABERTO, LocalDateTime.now().plusDays(2));
        OpcaoAposta opcao = criarOpcaoNoBanco(evento, "Vitória Casa", new BigDecimal("2.00"));
        SessaoAutenticada sessaoUser = autenticar(fixture.email(), "aposta123");

        MvcResult result = mockMvc.perform(comAutenticacaoECsrf(post("/api/apostas"), sessaoUser)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new ApostaRequestDTO(opcao.getId(), new BigDecimal("30.00")))))
                .andExpect(status().isCreated())
                .andReturn();
        ApostaResponseDTO criada = objectMapper.readValue(
                result.getResponse().getContentAsString(), ApostaResponseDTO.class);
        apostasCriadas.add(criada.id());

        SessaoAutenticada sessaoAdmin = autenticar("admin", "admin123");

        mockMvc.perform(comAutenticacaoECsrf(delete("/api/opcoes/{id}", opcao.getId()), sessaoAdmin))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status", is(409)))
                .andExpect(jsonPath("$.mensagem",
                        is("Não é possível remover uma opção de aposta com apostas vinculadas")));

        mockMvc.perform(comAutenticacaoECsrf(delete("/api/apostadores/{id}", fixture.apostador().getId()), sessaoAdmin))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status", is(409)))
                .andExpect(jsonPath("$.mensagem",
                        is("Não é possível excluir um apostador que possui apostas ou transações vinculadas")));

        assertThat(opcaoApostaRepository.findById(opcao.getId())).isPresent();
        assertThat(apostadorRepository.findById(fixture.apostador().getId())).isPresent();
    }

    @Test
    void deveDetectarConflitoDeVersaoViaOptimisticLockingEMapearPara409SemAlterarDados() throws Exception {
        ApostadorFixture fixture = criarApostadorComUsuario("version", new BigDecimal("100.00"));
        Long apostadorId = fixture.apostador().getId();
        Evento evento = criarEventoNoBanco(StatusEvento.ABERTO, LocalDateTime.now().plusDays(2));
        OpcaoAposta opcao = criarOpcaoNoBanco(evento, "Vitória", new BigDecimal("2.20"));
        SessaoAutenticada sessaoUser = autenticar(fixture.email(), "aposta123");

        // Parte 1 (padrão CarteiraControllerIntegrationTest): cópia obsoleta lança ObjectOptimisticLockingFailureException
        Apostador copia1 = apostadorRepository.findById(apostadorId).orElseThrow();
        Apostador copia2 = apostadorRepository.findById(apostadorId).orElseThrow();
        carteiraService.registrarTransacao(copia1, TipoTransacao.DEPOSITO, new BigDecimal("10.00"), null);

        assertThatThrownBy(() -> carteiraService.registrarTransacao(
                copia2, TipoTransacao.APOSTA, new BigDecimal("20.00"), null))
                .isInstanceOf(ObjectOptimisticLockingFailureException.class);

        // Parte 2: mesma colisão de @Version durante POST /api/apostas retorna 409 e faz rollback integral
        Apostador copiaStale = apostadorRepository.findById(apostadorId).orElseThrow();
        carteiraService.registrarTransacao(apostadorId, TipoTransacao.DEPOSITO, new BigDecimal("15.00"), null);

        try {
            doReturn(Optional.of(copiaStale)).when(apostadorRepository).findById(apostadorId);

            mockMvc.perform(comAutenticacaoECsrf(post("/api/apostas"), sessaoUser)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(
                                    new ApostaRequestDTO(opcao.getId(), new BigDecimal("20.00")))))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.status", is(409)))
                    .andExpect(jsonPath("$.mensagem",
                            is("Conflito de concorrência ao atualizar o registro. Tente novamente.")))
                    .andExpect(jsonPath("$.campos", empty()));
        } finally {
            reset(apostadorRepository);
        }

        Apostador noBanco = apostadorRepository.findById(apostadorId).orElseThrow();
        assertThat(noBanco.getSaldo()).isEqualByComparingTo("125.00");
        assertThat(apostaRepository.existsByApostadorId(apostadorId)).isFalse();
        assertThat(transacaoRepository.buscarExtrato(
                apostadorId, TipoTransacao.APOSTA, null, null,
                org.springframework.data.domain.Pageable.unpaged()).getContent()).isEmpty();
    }

    @Test
    void deveImpedirSaldoNegativoEmApostasSimultaneasEManterConsistenciaTransacional() throws Exception {
        ApostadorFixture fixture = criarApostadorComUsuario("concorrente", new BigDecimal("100.00"));
        Long apostadorId = fixture.apostador().getId();

        Evento evento1 = criarEventoNoBanco(StatusEvento.ABERTO, LocalDateTime.now().plusDays(2));
        Evento evento2 = criarEventoNoBanco(StatusEvento.ABERTO, LocalDateTime.now().plusDays(3));
        OpcaoAposta opcao1 = criarOpcaoNoBanco(evento1, "Vitória Casa", new BigDecimal("2.00"));
        OpcaoAposta opcao2 = criarOpcaoNoBanco(evento2, "Vitória Visitante", new BigDecimal("2.50"));

        int totalThreads = 4;
        List<SessaoAutenticada> sessoes = new ArrayList<>();
        for (int i = 0; i < totalThreads; i++) {
            sessoes.add(autenticar(fixture.email(), "aposta123"));
        }

        CountDownLatch prontas = new CountDownLatch(totalThreads);
        CountDownLatch largada = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(totalThreads);
        List<Future<Integer>> resultados = new ArrayList<>();

        try {
            for (int i = 0; i < totalThreads; i++) {
                final int idx = i;
                final Long opcaoId = (idx % 2 == 0) ? opcao1.getId() : opcao2.getId();
                final SessaoAutenticada sessao = sessoes.get(idx);

                resultados.add(pool.submit(() -> {
                    prontas.countDown();
                    assertThat(largada.await(5, TimeUnit.SECONDS)).isTrue();
                    MvcResult res = mockMvc.perform(comAutenticacaoECsrf(post("/api/apostas"), sessao)
                                    .contentType(MediaType.APPLICATION_JSON)
                                    .content(objectMapper.writeValueAsString(
                                            new ApostaRequestDTO(opcaoId, new BigDecimal("60.00")))))
                            .andReturn();
                    return res.getResponse().getStatus();
                }));
            }

            assertThat(prontas.await(5, TimeUnit.SECONDS)).isTrue();
            largada.countDown();

            List<Integer> statusCodes = new ArrayList<>();
            for (Future<Integer> future : resultados) {
                statusCodes.add(future.get(15, TimeUnit.SECONDS));
            }

            long criadas = statusCodes.stream().filter(s -> s == 201).count();
            long conflitos = statusCodes.stream().filter(s -> s == 409).count();

            assertThat(statusCodes).allMatch(s -> s == 201 || s == 409);
            assertThat(criadas).isEqualTo(1L);
            assertThat(conflitos).isEqualTo(totalThreads - 1L);
        } finally {
            pool.shutdownNow();
        }

        Apostador finalNoBanco = apostadorRepository.findById(apostadorId).orElseThrow();
        assertThat(finalNoBanco.getSaldo()).isEqualByComparingTo("40.00");
        assertThat(finalNoBanco.getSaldo()).isGreaterThanOrEqualTo(BigDecimal.ZERO);

        List<Aposta> apostasPersistidas = apostaRepository.findAll().stream()
                .filter(a -> a.getApostador() != null && apostadorId.equals(a.getApostador().getId()))
                .toList();
        assertThat(apostasPersistidas).hasSize(1);
        assertThat(apostasPersistidas.get(0).getValor()).isEqualByComparingTo("60.00");
        assertThat(apostasPersistidas.get(0).getStatus()).isEqualTo(StatusAposta.PENDENTE);

        List<Transacao> transacoesAposta = transacaoRepository.buscarExtrato(
                        apostadorId, TipoTransacao.APOSTA, null, null,
                        org.springframework.data.domain.Pageable.unpaged())
                .getContent();
        assertThat(transacoesAposta).hasSize(1);
        assertThat(transacoesAposta.get(0).getValor()).isEqualByComparingTo("60.00");
        assertThat(transacoesAposta.get(0).getSaldoApos()).isEqualByComparingTo("40.00");
        assertThat(transacoesAposta.get(0).getApostaId()).isEqualTo(apostasPersistidas.get(0).getId());
    }

    private static Stream<org.junit.jupiter.params.provider.Arguments> opcoesInvalidasJson() {
        return Stream.of(
                org.junit.jupiter.params.provider.Arguments.of("{\"opcaoId\": -1, \"valor\": 10.00}", "opcaoId"),
                org.junit.jupiter.params.provider.Arguments.of("{\"opcaoId\": 0, \"valor\": 10.00}", "opcaoId"),
                org.junit.jupiter.params.provider.Arguments.of("{\"opcaoId\": null, \"valor\": 10.00}", "opcaoId"),
                org.junit.jupiter.params.provider.Arguments.of("{\"opcaoId\": 1, \"valor\": ", null)
        );
    }

    private ApostadorFixture criarApostadorComUsuario(String prefixo, BigDecimal saldoInicial) {
        String email = prefixo + "." + UUID.randomUUID().toString().substring(0, 8) + "@cassino.com";
        Apostador apostador = apostadorRepository.save(new Apostador(
                "Apostador " + prefixo,
                email,
                LocalDate.of(1995, 5, 15),
                saldoInicial));
        apostadoresCriados.add(apostador.getId());

        appUserRepository.save(new AppUser(
                email,
                passwordEncoder.encode("aposta123"),
                Role.USER,
                apostador));
        return new ApostadorFixture(apostador, email);
    }

    private Evento criarEventoNoBanco(StatusEvento status, LocalDateTime dataHoraInicio) {
        Evento evento = eventoRepository.save(new Evento(
                "Equipe A x Equipe B " + UUID.randomUUID().toString().substring(0, 6),
                "Futebol",
                dataHoraInicio,
                status));
        eventosCriados.add(evento.getId());
        return evento;
    }

    private OpcaoAposta criarOpcaoNoBanco(Evento evento, String descricao, BigDecimal odd) {
        OpcaoAposta opcao = opcaoApostaRepository.save(new OpcaoAposta(evento, descricao, odd));
        opcoesCriadas.add(opcao.getId());
        return opcao;
    }

    private MockHttpServletRequestBuilder comAutenticacaoECsrf(
            MockHttpServletRequestBuilder builder,
            SessaoAutenticada sessao) {
        return builder
                .session(sessao.session())
                .cookie(sessao.csrf().cookie())
                .header(sessao.csrf().headerName(), sessao.csrf().token());
    }

    private CsrfState obterCsrf(MockHttpSession session) throws Exception {
        MockHttpServletRequestBuilder req = get("/api/auth/csrf");
        if (session != null) {
            req.session(session);
        }
        MvcResult result = mockMvc.perform(req)
                .andExpect(status().isOk())
                .andReturn();
        CsrfResponseDTO dto = objectMapper.readValue(
                result.getResponse().getContentAsString(), CsrfResponseDTO.class);
        Cookie cookie = result.getResponse().getCookie("XSRF-TOKEN");
        assertThat(cookie).isNotNull();
        return new CsrfState(dto.token(), dto.headerName(), cookie);
    }

    private SessaoAutenticada autenticar(String username, String password) throws Exception {
        CsrfState csrfInicial = obterCsrf(null);

        MvcResult loginResult = mockMvc.perform(post("/api/auth/login")
                        .cookie(csrfInicial.cookie())
                        .header(csrfInicial.headerName(), csrfInicial.token())
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .param("username", username)
                        .param("password", password))
                .andExpect(status().isOk())
                .andReturn();

        MockHttpSession session = (MockHttpSession) loginResult.getRequest().getSession(false);
        assertThat(session).isNotNull();
        AuthUserResponseDTO usuario = objectMapper.readValue(
                loginResult.getResponse().getContentAsString(), AuthUserResponseDTO.class);
        CsrfState csrfAtualizado = obterCsrf(session);
        return new SessaoAutenticada(session, csrfAtualizado, usuario);
    }

    private record ApostadorFixture(Apostador apostador, String email) {
    }

    private record CsrfState(String token, String headerName, Cookie cookie) {
    }

    private record SessaoAutenticada(MockHttpSession session, CsrfState csrf, AuthUserResponseDTO usuario) {
    }
}
