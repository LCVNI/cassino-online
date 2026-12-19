package com.uneb.lp3.cassino.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.uneb.lp3.cassino.dto.ApostaRequestDTO;
import com.uneb.lp3.cassino.dto.ApostaResponseDTO;
import com.uneb.lp3.cassino.dto.AuthUserResponseDTO;
import com.uneb.lp3.cassino.dto.CsrfResponseDTO;
import com.uneb.lp3.cassino.dto.PageDTO;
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
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest
@AutoConfigureMockMvc
class HistoricoApostasIntegrationTest {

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
    void deveRetornar401SemAutenticacao403ComoAdminE200ComoUser() throws Exception {
        mockMvc.perform(get("/api/apostas"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status", is(401)))
                .andExpect(jsonPath("$.mensagem", is("Autenticação necessária")))
                .andExpect(jsonPath("$.campos", empty()));

        SessaoAutenticada sessaoAdmin = autenticar("admin", "admin123");
        mockMvc.perform(get("/api/apostas").session(sessaoAdmin.session()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status", is(403)))
                .andExpect(jsonPath("$.mensagem", is("Acesso negado")));

        ApostadorFixture user = criarApostadorComUsuario("histvazio", BigDecimal.ZERO.setScale(2));
        SessaoAutenticada sessaoUser = autenticar(user.email(), "aposta123");
        mockMvc.perform(get("/api/apostas").session(sessaoUser.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", empty()))
                .andExpect(jsonPath("$.totalElements", is(0)))
                .andExpect(jsonPath("$.totalPages", is(0)));
    }

    @Test
    void deveIsolarPorSessaoOrdenarDecrescentePaginarEIncluirSimplesEMultipla() throws Exception {
        ApostadorFixture userA = criarApostadorComUsuario("histA", new BigDecimal("500.00"));
        ApostadorFixture userB = criarApostadorComUsuario("histB", new BigDecimal("500.00"));

        Evento evFuturo1 = criarEventoNoBanco("Time A x Time B", StatusEvento.ABERTO, LocalDateTime.now().plusDays(2));
        Evento evFuturo2 = criarEventoNoBanco("Time C x Time D", StatusEvento.ABERTO, LocalDateTime.now().plusDays(3));
        Evento evEncerrado = criarEventoNoBanco("Time E x Time F", StatusEvento.ENCERRADO, LocalDateTime.now().minusDays(1));

        OpcaoAposta opFut1 = criarOpcaoNoBanco(evFuturo1, "Vitória A", new BigDecimal("2.10"));
        OpcaoAposta opFut2 = criarOpcaoNoBanco(evFuturo2, "Vitória C", new BigDecimal("1.80"));
        OpcaoAposta opEnc = criarOpcaoNoBanco(evEncerrado, "Vitória E", new BigDecimal("2.50"));

        // Bets mais antigas gravadas no banco para cobrir GANHA, PERDIDA, ANULADA e ordenação por dataHora/id
        Aposta a1Ganha = salvarApostaSimples(userA.apostador(), opEnc, "20.00", "2.50", "50.00",
                StatusAposta.GANHA, LocalDateTime.now().minusHours(5));
        Aposta a2Perdida = salvarApostaSimples(userA.apostador(), opEnc, "15.00", "2.50", null,
                StatusAposta.PERDIDA, LocalDateTime.now().minusHours(4));
        Aposta a3Anulada = salvarApostaSimples(userA.apostador(), opEnc, "10.00", "2.50", null,
                StatusAposta.ANULADA, LocalDateTime.now().minusHours(3));

        // Bets mais recentes via HTTP (PENDENTE: uma simples e uma múltipla)
        SessaoAutenticada sessaoA = autenticar(userA.email(), "aposta123");
        ApostaResponseDTO a4Simples = registrarApostaViaApi(
                sessaoA, new ApostaRequestDTO(opFut1.getId(), new BigDecimal("25.00")));
        ApostaResponseDTO a5Multipla = registrarApostaViaApi(
                sessaoA, ApostaRequestDTO.multipla(List.of(opFut1.getId(), opFut2.getId()), new BigDecimal("30.00")));

        // Aposta de outro usuário não pode vazar para userA
        SessaoAutenticada sessaoB = autenticar(userB.email(), "aposta123");
        ApostaResponseDTO b1Simples = registrarApostaViaApi(
                sessaoB, new ApostaRequestDTO(opFut1.getId(), new BigDecimal("40.00")));

        // Página 0 (size=2): a5Multipla, a4Simples
        MvcResult page0Result = mockMvc.perform(get("/api/apostas")
                        .session(sessaoA.session())
                        .param("page", "0")
                        .param("size", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)))
                .andExpect(jsonPath("$.totalElements", is(5)))
                .andExpect(jsonPath("$.totalPages", is(3)))
                .andReturn();

        PageDTO<ApostaResponseDTO> page0 = lerPaginaApostas(page0Result);
        assertThat(page0.content())
                .extracting(ApostaResponseDTO::id)
                .containsExactly(a5Multipla.id(), a4Simples.id());

        ApostaResponseDTO itemMultipla = page0.content().get(0);
        assertThat(itemMultipla.multipla()).isTrue();
        assertThat(itemMultipla.eventoId()).isNull();
        assertThat(itemMultipla.opcaoId()).isNull();
        assertThat(itemMultipla.eventoParticipantes()).isNull();
        assertThat(itemMultipla.opcaoDescricao()).isNull();
        assertThat(itemMultipla.oddRegistrada()).isEqualByComparingTo("3.78");
        assertThat(itemMultipla.retornoPotencial()).isEqualByComparingTo("113.40");
        assertThat(itemMultipla.selecoes()).hasSize(2);
        assertThat(itemMultipla.selecoes().get(0).opcaoId()).isEqualTo(opFut1.getId());
        assertThat(itemMultipla.selecoes().get(1).opcaoId()).isEqualTo(opFut2.getId());

        ApostaResponseDTO itemSimples = page0.content().get(1);
        assertThat(itemSimples.multipla()).isFalse();
        assertThat(itemSimples.selecoes()).isEmpty();
        assertThat(itemSimples.eventoId()).isEqualTo(evFuturo1.getId());
        assertThat(itemSimples.opcaoId()).isEqualTo(opFut1.getId());
        assertThat(itemSimples.eventoParticipantes()).isEqualTo(evFuturo1.getParticipantes());
        assertThat(itemSimples.opcaoDescricao()).isEqualTo("Vitória A");
        assertThat(itemSimples.retornoPotencial()).isEqualByComparingTo("52.50");

        // Página 1 (size=2): a3Anulada, a2Perdida
        MvcResult page1Result = mockMvc.perform(get("/api/apostas")
                        .session(sessaoA.session())
                        .param("page", "1")
                        .param("size", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)))
                .andReturn();

        PageDTO<ApostaResponseDTO> page1 = lerPaginaApostas(page1Result);
        assertThat(page1.content())
                .extracting(ApostaResponseDTO::id)
                .containsExactly(a3Anulada.getId(), a2Perdida.getId());

        // Página 2 (size=2): a1Ganha
        MvcResult page2Result = mockMvc.perform(get("/api/apostas")
                        .session(sessaoA.session())
                        .param("page", "2")
                        .param("size", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andReturn();

        PageDTO<ApostaResponseDTO> page2 = lerPaginaApostas(page2Result);
        assertThat(page2.content())
                .extracting(ApostaResponseDTO::id)
                .containsExactly(a1Ganha.getId());

        // User B só enxerga sua própria aposta
        MvcResult userBResult = mockMvc.perform(get("/api/apostas").session(sessaoB.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements", is(1)))
                .andReturn();

        PageDTO<ApostaResponseDTO> pageB = lerPaginaApostas(userBResult);
        assertThat(pageB.content())
                .extracting(ApostaResponseDTO::id)
                .containsExactly(b1Simples.id());
    }

    @Test
    void deveFiltrarPorStatusETambemAceitarStatusEmBranco() throws Exception {
        ApostadorFixture user = criarApostadorComUsuario("histfiltro", new BigDecimal("200.00"));
        Evento evento = criarEventoNoBanco("Filtro Evento", StatusEvento.ABERTO, LocalDateTime.now().plusDays(2));
        OpcaoAposta opcao = criarOpcaoNoBanco(evento, "Empate", new BigDecimal("3.00"));

        LocalDateTime agora = LocalDateTime.now().withNano(0);
        Aposta pendente = salvarApostaSimples(user.apostador(), opcao, "10.00", "3.00", null,
                StatusAposta.PENDENTE, agora.minusMinutes(40));
        Aposta ganha = salvarApostaSimples(user.apostador(), opcao, "20.00", "3.00", "60.00",
                StatusAposta.GANHA, agora.minusMinutes(30));
        Aposta perdida = salvarApostaSimples(user.apostador(), opcao, "15.00", "3.00", null,
                StatusAposta.PERDIDA, agora.minusMinutes(20));
        Aposta anulada = salvarApostaSimples(user.apostador(), opcao, "25.00", "3.00", null,
                StatusAposta.ANULADA, agora.minusMinutes(10));

        SessaoAutenticada sessao = autenticar(user.email(), "aposta123");

        mockMvc.perform(get("/api/apostas").session(sessao.session()).param("status", "PENDENTE"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements", is(1)))
                .andExpect(jsonPath("$.content[0].id", is(pendente.getId().intValue())))
                .andExpect(jsonPath("$.content[0].status", is("PENDENTE")));

        MvcResult ganhaResult = mockMvc.perform(get("/api/apostas").session(sessao.session()).param("status", "GANHA"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements", is(1)))
                .andExpect(jsonPath("$.content[0].id", is(ganha.getId().intValue())))
                .andReturn();
        assertThat(lerPaginaApostas(ganhaResult).content().get(0).premio()).isEqualByComparingTo("60.00");

        mockMvc.perform(get("/api/apostas").session(sessao.session()).param("status", "PERDIDA"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements", is(1)))
                .andExpect(jsonPath("$.content[0].id", is(perdida.getId().intValue())))
                .andExpect(jsonPath("$.content[0].status", is("PERDIDA")));

        mockMvc.perform(get("/api/apostas").session(sessao.session()).param("status", "ANULADA"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements", is(1)))
                .andExpect(jsonPath("$.content[0].id", is(anulada.getId().intValue())))
                .andExpect(jsonPath("$.content[0].status", is("ANULADA")));

        // status em branco equivale a omitido -> retorna todas
        mockMvc.perform(get("/api/apostas").session(sessao.session()).param("status", ""))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements", is(4)));
    }

    @Test
    void deveRetornar400ParaStatusInvalido() throws Exception {
        ApostadorFixture user = criarApostadorComUsuario("hist400", BigDecimal.ZERO.setScale(2));
        SessaoAutenticada sessao = autenticar(user.email(), "aposta123");

        mockMvc.perform(get("/api/apostas")
                        .session(sessao.session())
                        .param("status", "INVALIDO"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)))
                .andExpect(jsonPath("$.mensagem", not(empty())))
                .andExpect(jsonPath("$.campos", empty()));
    }

    @ParameterizedTest
    @CsvSource({
        "page, -1",
        "size, 0",
        "size, 101"
    })
    void deveRetornar400ParaPaginacaoInvalida(String param, String valor) throws Exception {
        ApostadorFixture user = criarApostadorComUsuario("histpag", BigDecimal.ZERO.setScale(2));
        SessaoAutenticada sessao = autenticar(user.email(), "aposta123");

        mockMvc.perform(get("/api/apostas")
                        .session(sessao.session())
                        .param(param, valor))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)))
                .andExpect(jsonPath("$.mensagem", is("Erro de validação nos parâmetros da requisição")))
                .andExpect(jsonPath("$.campos", hasSize(1)))
                .andExpect(jsonPath("$.campos[0].campo", is(param)));
    }

    private PageDTO<ApostaResponseDTO> lerPaginaApostas(MvcResult result) throws Exception {
        return objectMapper.readValue(
                result.getResponse().getContentAsString(),
                new TypeReference<PageDTO<ApostaResponseDTO>>() {});
    }

    private ApostaResponseDTO registrarApostaViaApi(
            SessaoAutenticada sessaoUser,
            ApostaRequestDTO payload) throws Exception {
        MvcResult result = mockMvc.perform(comAutenticacaoECsrf(post("/api/apostas"), sessaoUser)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payload)))
                .andExpect(status().isCreated())
                .andReturn();

        ApostaResponseDTO criada = objectMapper.readValue(
                result.getResponse().getContentAsString(), ApostaResponseDTO.class);
        apostasCriadas.add(criada.id());
        return criada;
    }

    private Aposta salvarApostaSimples(
            Apostador apostador,
            OpcaoAposta opcao,
            String valor,
            String odd,
            String premio,
            StatusAposta status,
            LocalDateTime dataHora) {
        Aposta aposta = apostaRepository.save(new Aposta(
                apostador,
                opcao,
                new BigDecimal(valor),
                new BigDecimal(odd),
                premio != null ? new BigDecimal(premio) : null,
                status,
                dataHora));
        apostasCriadas.add(aposta.getId());
        return aposta;
    }

    private ApostadorFixture criarApostadorComUsuario(String prefixo, BigDecimal saldoInicial) {
        String sufixo = UUID.randomUUID().toString().substring(0, 8);
        String email = prefixo + "." + sufixo + "@cassino.com";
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

    private Evento criarEventoNoBanco(String participantesBase, StatusEvento status, LocalDateTime dataHoraInicio) {
        Evento evento = eventoRepository.save(new Evento(
                participantesBase + " " + UUID.randomUUID().toString().substring(0, 6),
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
        builder.session(sessao.session())
                .header(sessao.csrf().headerName(), sessao.csrf().token());
        if (sessao.csrf().cookie() != null) {
            builder.cookie(sessao.csrf().cookie());
        }
        return builder;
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
        assertThat(dto.token()).isNotBlank();
        Cookie cookie = result.getResponse().getCookie("XSRF-TOKEN");
        MockHttpSession sessionObtida = (MockHttpSession) result.getRequest().getSession(false);
        assertThat(cookie != null || sessionObtida != null).isTrue();
        return new CsrfState(dto.token(), dto.headerName(), cookie, sessionObtida);
    }

    private SessaoAutenticada autenticar(String username, String password) throws Exception {
        CsrfState csrfInicial = obterCsrf(null);

        MockHttpServletRequestBuilder loginReq = post("/api/auth/login")
                .header(csrfInicial.headerName(), csrfInicial.token())
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .param("username", username)
                .param("password", password);
        if (csrfInicial.session() != null) {
            loginReq.session(csrfInicial.session());
        }
        if (csrfInicial.cookie() != null) {
            loginReq.cookie(csrfInicial.cookie());
        }

        MvcResult loginResult = mockMvc.perform(loginReq)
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
