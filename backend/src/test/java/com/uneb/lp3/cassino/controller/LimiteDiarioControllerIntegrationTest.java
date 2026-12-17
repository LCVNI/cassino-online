package com.uneb.lp3.cassino.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.uneb.lp3.cassino.dto.ApostaRequestDTO;
import com.uneb.lp3.cassino.dto.ApostaResponseDTO;
import com.uneb.lp3.cassino.dto.ApostadorResponseDTO;
import com.uneb.lp3.cassino.dto.AuthUserResponseDTO;
import com.uneb.lp3.cassino.dto.CsrfResponseDTO;
import com.uneb.lp3.cassino.dto.LimiteDiarioRequestDTO;
import com.uneb.lp3.cassino.enums.Role;
import com.uneb.lp3.cassino.enums.StatusAposta;
import com.uneb.lp3.cassino.enums.StatusEvento;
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
import jakarta.servlet.http.Cookie;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest
@AutoConfigureMockMvc
class LimiteDiarioControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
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
    private PasswordEncoder passwordEncoder;

    private final List<Long> apostasCriadas = new ArrayList<>();
    private final List<Long> apostadoresCriados = new ArrayList<>();
    private final List<Long> opcoesCriadas = new ArrayList<>();
    private final List<Long> eventosCriados = new ArrayList<>();

    @AfterEach
    void limparFixtures() {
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
    void deveRetornar401SemAutenticacaoE403SemCsrfOuComoOutroUser() throws Exception {
        ApostadorFixture userA = criarApostadorComUsuario("limauthA", new BigDecimal("100.00"));
        ApostadorFixture userB = criarApostadorComUsuario("limauthB", new BigDecimal("100.00"));
        String body = "{\"valor\": 150.00}";

        CsrfState csrfAnonimo = obterCsrf(null);
        mockMvc.perform(comCsrf(
                        put("/api/apostadores/{id}/limite-diario", userA.apostador().getId()), csrfAnonimo)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status", is(401)))
                .andExpect(jsonPath("$.mensagem", is("Autenticação necessária")))
                .andExpect(jsonPath("$.campos", empty()));

        SessaoAutenticada sessaoA = autenticar(userA.email(), "aposta123");
        mockMvc.perform(put("/api/apostadores/{id}/limite-diario", userA.apostador().getId())
                        .session(sessaoA.session())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status", is(403)))
                .andExpect(jsonPath("$.mensagem", is("Acesso negado")));

        mockMvc.perform(comAutenticacaoECsrf(
                        put("/api/apostadores/{id}/limite-diario", userB.apostador().getId()), sessaoA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status", is(403)))
                .andExpect(jsonPath("$.mensagem", is("Acesso negado")));

        assertThat(apostadorRepository.findById(userA.apostador().getId()).orElseThrow().getLimiteDiario()).isNull();
        assertThat(apostadorRepository.findById(userB.apostador().getId()).orElseThrow().getLimiteDiario()).isNull();
    }

    @Test
    void deveDefinirLimiteDiarioComoProprioUserEComoAdmin() throws Exception {
        ApostadorFixture fixture = criarApostadorComUsuario("limok", new BigDecimal("500.00"));
        SessaoAutenticada sessaoUser = autenticar(fixture.email(), "aposta123");

        MvcResult userResult = mockMvc.perform(comAutenticacaoECsrf(
                        put("/api/apostadores/{id}/limite-diario", fixture.apostador().getId()), sessaoUser)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"valor\": 150.5}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id", is(fixture.apostador().getId().intValue())))
                .andReturn();

        ApostadorResponseDTO dtoUser = objectMapper.readValue(
                userResult.getResponse().getContentAsString(), ApostadorResponseDTO.class);
        assertThat(dtoUser.limiteDiario()).isEqualByComparingTo("150.50");
        assertThat(dtoUser.limiteDiario().scale()).isEqualTo(2);

        SessaoAutenticada sessaoAdmin = autenticar("admin", "admin123");
        MvcResult adminResult = mockMvc.perform(comAutenticacaoECsrf(
                        put("/api/apostadores/{id}/limite-diario", fixture.apostador().getId()), sessaoAdmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LimiteDiarioRequestDTO(new BigDecimal("300.00")))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id", is(fixture.apostador().getId().intValue())))
                .andReturn();

        ApostadorResponseDTO dtoAdmin = objectMapper.readValue(
                adminResult.getResponse().getContentAsString(), ApostadorResponseDTO.class);
        assertThat(dtoAdmin.limiteDiario()).isEqualByComparingTo("300.00");

        Apostador persistido = apostadorRepository.findById(fixture.apostador().getId()).orElseThrow();
        assertThat(persistido.getLimiteDiario()).isEqualByComparingTo("300.00");
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "0.00", "-10", "-10.00", "10.123"})
    void deveRetornar400ParaValoresDeLimiteDiarioInvalidos(String valorJson) throws Exception {
        ApostadorFixture fixture = criarApostadorComUsuario("lim400", new BigDecimal("100.00"));
        SessaoAutenticada sessaoUser = autenticar(fixture.email(), "aposta123");

        mockMvc.perform(comAutenticacaoECsrf(
                        put("/api/apostadores/{id}/limite-diario", fixture.apostador().getId()), sessaoUser)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"valor\": " + valorJson + "}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)))
                .andExpect(jsonPath("$.mensagem", is("Erro de validação nos dados enviados")))
                .andExpect(jsonPath("$.campos[*].campo", hasItem("valor")));
    }

    @Test
    void deveRetornar400ParaIdInvalidoOuJsonMalformadoE404ParaIdInexistente() throws Exception {
        SessaoAutenticada sessaoAdmin = autenticar("admin", "admin123");

        mockMvc.perform(comAutenticacaoECsrf(put("/api/apostadores/abc/limite-diario"), sessaoAdmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"valor\": 100.00}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)))
                .andExpect(jsonPath("$.mensagem", not(empty())))
                .andExpect(jsonPath("$.campos", empty()));

        ApostadorFixture fixture = criarApostadorComUsuario("limjson", new BigDecimal("100.00"));
        mockMvc.perform(comAutenticacaoECsrf(
                        put("/api/apostadores/{id}/limite-diario", fixture.apostador().getId()), sessaoAdmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{ \"valor\": "))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)))
                .andExpect(jsonPath("$.mensagem", is("Corpo da requisição inválido ou malformado")))
                .andExpect(jsonPath("$.campos", empty()));

        for (long idInexistente : List.of(99999L, -1L)) {
            mockMvc.perform(comAutenticacaoECsrf(
                            put("/api/apostadores/{id}/limite-diario", idInexistente), sessaoAdmin)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"valor\": 100.00}"))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.status", is(404)))
                    .andExpect(jsonPath("$.mensagem", is("Registro não encontrado com o id: " + idInexistente)))
                    .andExpect(jsonPath("$.campos", empty()));
        }
    }

    @Test
    void devePermitirApostaAteOLimiteExatoBloquearExcedenteELiberarAposRemocaoDoLimite() throws Exception {
        ApostadorFixture fixture = criarApostadorComUsuario("limfluxo", new BigDecimal("500.00"));
        Evento evento = criarEventoNoBanco(StatusEvento.ABERTO, LocalDateTime.now().plusDays(2));
        OpcaoAposta opcao = criarOpcaoNoBanco(evento, "Vitória Casa", new BigDecimal("2.00"));
        SessaoAutenticada sessaoUser = autenticar(fixture.email(), "aposta123");

        // 1. Define limite diário de R$ 100,00
        MvcResult limiteResult = mockMvc.perform(comAutenticacaoECsrf(
                        put("/api/apostadores/{id}/limite-diario", fixture.apostador().getId()), sessaoUser)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"valor\": 100.00}"))
                .andExpect(status().isOk())
                .andReturn();
        ApostadorResponseDTO comLimite = objectMapper.readValue(
                limiteResult.getResponse().getContentAsString(), ApostadorResponseDTO.class);
        assertThat(comLimite.limiteDiario()).isEqualByComparingTo("100.00");

        // 2. Primeira aposta de R$ 40,00 dentro do limite -> 201
        ApostaResponseDTO aposta1 = registrarApostaViaApi(sessaoUser, opcao.getId(), new BigDecimal("40.00"));
        assertThat(aposta1.valor()).isEqualByComparingTo("40.00");

        // 3. Segunda aposta de R$ 60,00 atingindo exatamente o limite (40 + 60 = 100) -> 201
        ApostaResponseDTO aposta2 = registrarApostaViaApi(sessaoUser, opcao.getId(), new BigDecimal("60.00"));
        assertThat(aposta2.valor()).isEqualByComparingTo("60.00");

        // 4. Terceira aposta de R$ 1,00 excedendo o limite (100 + 1 > 100) -> 409
        mockMvc.perform(comAutenticacaoECsrf(post("/api/apostas"), sessaoUser)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new ApostaRequestDTO(opcao.getId(), new BigDecimal("1.00")))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status", is(409)))
                .andExpect(jsonPath("$.mensagem", is("Limite diário de apostas excedido")))
                .andExpect(jsonPath("$.campos", empty()));

        // Saldo deve permanecer 400.00 (500 - 40 - 60)
        assertThat(apostadorRepository.findById(fixture.apostador().getId()).orElseThrow().getSaldo())
                .isEqualByComparingTo("400.00");

        // 5. Remove limite com {"valor": null} -> 200
        mockMvc.perform(comAutenticacaoECsrf(
                        put("/api/apostadores/{id}/limite-diario", fixture.apostador().getId()), sessaoUser)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"valor\": null}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.limiteDiario", nullValue()));

        // 6. Nova aposta de R$ 150,00 agora é aceita -> 201
        ApostaResponseDTO aposta3 = registrarApostaViaApi(sessaoUser, opcao.getId(), new BigDecimal("150.00"));
        assertThat(aposta3.valor()).isEqualByComparingTo("150.00");
        assertThat(apostadorRepository.findById(fixture.apostador().getId()).orElseThrow().getSaldo())
                .isEqualByComparingTo("250.00");
    }

    @Test
    void naoDeveContabilizarApostaAnuladaNoLimiteDiario() throws Exception {
        ApostadorFixture fixture = criarApostadorComUsuario("limanulada", new BigDecimal("200.00"));
        Evento eventoCancelavel = criarEventoNoBanco(StatusEvento.ABERTO, LocalDateTime.now().plusDays(2));
        Evento eventoAtivo = criarEventoNoBanco(StatusEvento.ABERTO, LocalDateTime.now().plusDays(3));
        OpcaoAposta opcaoCancelavel = criarOpcaoNoBanco(eventoCancelavel, "Vitória A", new BigDecimal("2.10"));
        OpcaoAposta opcaoAtiva = criarOpcaoNoBanco(eventoAtivo, "Vitória B", new BigDecimal("1.95"));

        SessaoAutenticada sessaoUser = autenticar(fixture.email(), "aposta123");
        SessaoAutenticada sessaoAdmin = autenticar("admin", "admin123");

        // Define limite diário de R$ 60,00
        mockMvc.perform(comAutenticacaoECsrf(
                        put("/api/apostadores/{id}/limite-diario", fixture.apostador().getId()), sessaoUser)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"valor\": 60.00}"))
                .andExpect(status().isOk());

        // Realiza aposta de R$ 60,00 no evento cancelável
        ApostaResponseDTO apostaInicial = registrarApostaViaApi(
                sessaoUser, opcaoCancelavel.getId(), new BigDecimal("60.00"));

        // Enquanto PENDENTE, uma nova aposta de R$ 10,00 excede o limite -> 409
        mockMvc.perform(comAutenticacaoECsrf(post("/api/apostas"), sessaoUser)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new ApostaRequestDTO(opcaoAtiva.getId(), new BigDecimal("10.00")))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status", is(409)))
                .andExpect(jsonPath("$.mensagem", is("Limite diário de apostas excedido")));

        // Admin cancela o evento -> aposta é estornada e passa para ANULADA
        mockMvc.perform(comAutenticacaoECsrf(
                        post("/api/eventos/{id}/cancelamento", eventoCancelavel.getId()), sessaoAdmin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.anuladas", is(1)));

        Aposta anulada = apostaRepository.findById(apostaInicial.id()).orElseThrow();
        assertThat(anulada.getStatus()).isEqualTo(StatusAposta.ANULADA);

        // Após anulação, o limite diário volta a estar livre: nova aposta de R$ 60,00 deve ser aceita -> 201
        ApostaResponseDTO apostaSubsequente = registrarApostaViaApi(
                sessaoUser, opcaoAtiva.getId(), new BigDecimal("60.00"));
        assertThat(apostaSubsequente.valor()).isEqualByComparingTo("60.00");
        assertThat(apostaSubsequente.status()).isEqualTo(StatusAposta.PENDENTE);
    }

    private ApostaResponseDTO registrarApostaViaApi(
            SessaoAutenticada sessaoUser,
            Long opcaoId,
            BigDecimal valor) throws Exception {
        MvcResult result = mockMvc.perform(comAutenticacaoECsrf(post("/api/apostas"), sessaoUser)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ApostaRequestDTO(opcaoId, valor))))
                .andExpect(status().isCreated())
                .andReturn();

        ApostaResponseDTO criada = objectMapper.readValue(
                result.getResponse().getContentAsString(), ApostaResponseDTO.class);
        apostasCriadas.add(criada.id());
        return criada;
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
                "Time A x Time B " + UUID.randomUUID().toString().substring(0, 6),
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

    private MockHttpServletRequestBuilder comCsrf(
            MockHttpServletRequestBuilder builder,
            CsrfState csrf) {
        if (csrf.session() != null) {
            builder.session(csrf.session());
        }
        if (csrf.cookie() != null) {
            builder.cookie(csrf.cookie());
        }
        return builder.header(csrf.headerName(), csrf.token());
    }

    private MockHttpServletRequestBuilder comAutenticacaoECsrf(
            MockHttpServletRequestBuilder builder,
            SessaoAutenticada sessao) {
        builder.session(sessao.session())
                .header(sessao.csrf().headerName(), sessao.csrf().token());
        if (sessao.csrf().cookie() != null) {
            builder.cookie(sessao.csrf().cookie());
        }
        return builder;
    }

    private CsrfState obterCsrf(MockHttpSession session) throws Exception {
        MockHttpServletRequestBuilder req = getCsrfRequest(session);
        MvcResult result = mockMvc.perform(req)
                .andExpect(status().isOk())
                .andReturn();
        CsrfResponseDTO dto = objectMapper.readValue(
                result.getResponse().getContentAsString(), CsrfResponseDTO.class);
        assertThat(dto.token()).isNotBlank();
        Cookie cookie = result.getResponse().getCookie("XSRF-TOKEN");
        MockHttpSession sessionObtida = (MockHttpSession) result.getRequest().getSession(false);
        assertThat(cookie != null || sessionObtida != null).isTrue();
        return new CsrfState(dto.token(), dto.headerName(), cookie, sessionObtida);
    }

    private MockHttpServletRequestBuilder getCsrfRequest(MockHttpSession session) {
        MockHttpServletRequestBuilder req = org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get(
                "/api/auth/csrf");
        if (session != null) {
            req.session(session);
        }
        return req;
    }

    private SessaoAutenticada autenticar(String username, String password) throws Exception {
        CsrfState csrfInicial = obterCsrf(null);

        MvcResult loginResult = mockMvc.perform(comCsrf(post("/api/auth/login"), csrfInicial)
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

    private record CsrfState(String token, String headerName, Cookie cookie, MockHttpSession session) {
    }

    private record SessaoAutenticada(MockHttpSession session, CsrfState csrf, AuthUserResponseDTO usuario) {
    }
}
