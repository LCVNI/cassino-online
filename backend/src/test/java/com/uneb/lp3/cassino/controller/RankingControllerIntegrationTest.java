package com.uneb.lp3.cassino.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.uneb.lp3.cassino.dto.AuthUserResponseDTO;
import com.uneb.lp3.cassino.dto.CsrfResponseDTO;
import com.uneb.lp3.cassino.dto.PageDTO;
import com.uneb.lp3.cassino.dto.RankingItemResponseDTO;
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
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest
@AutoConfigureMockMvc
class RankingControllerIntegrationTest {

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
    void deveRetornar401SemAutenticacaoEPermitirConsultaParaUserEAdmin() throws Exception {
        mockMvc.perform(get("/api/ranking"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status", is(401)))
                .andExpect(jsonPath("$.mensagem", is("Autenticação necessária")))
                .andExpect(jsonPath("$.campos", empty()));

        ApostadorFixture user = criarApostadorComUsuario("rankuser");
        SessaoAutenticada sessaoUser = autenticar(user.email(), "aposta123");
        mockMvc.perform(get("/api/ranking")
                        .session(sessaoUser.session())
                        .param("inicio", "2010-01-01")
                        .param("fim", "2010-01-31"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", empty()))
                .andExpect(jsonPath("$.totalElements", is(0)))
                .andExpect(jsonPath("$.totalPages", is(0)));

        SessaoAutenticada sessaoAdmin = autenticar("admin", "admin123");
        mockMvc.perform(get("/api/ranking")
                        .session(sessaoAdmin.session())
                        .param("inicio", "2010-01-01")
                        .param("fim", "2010-01-31"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", empty()))
                .andExpect(jsonPath("$.totalElements", is(0)));
    }

    @Test
    void deveAgregarLucroSomenteDeApostasGanhaEPerdidaNoPeriodoComLucroNegativoEPaginacao() throws Exception {
        Evento evento = criarEventoNoBanco(StatusEvento.ENCERRADO, LocalDateTime.of(2024, 6, 15, 20, 0));
        OpcaoAposta opcao = criarOpcaoNoBanco(evento, "Vitória Casa", new BigDecimal("2.50"));

        ApostadorFixture lider = criarApostadorComUsuario("Lider Positivo");
        ApostadorFixture meio = criarApostadorComUsuario("Segundo Lugar");
        ApostadorFixture negativo = criarApostadorComUsuario("Apenas Perdidas");
        ApostadorFixture ignorado = criarApostadorComUsuario("Pendente Anulada");

        // Líder: GANHA (100 -> 250) + PERDIDA (50 -> null) => lucro +100.00;
        // PENDENTE, ANULADA e fora do período (2024-07-01T00:00:00) devem ser ignoradas
        salvarAposta(lider.apostador(), opcao, "100.00", "2.50", "250.00", StatusAposta.GANHA,
                LocalDateTime.of(2024, 6, 10, 12, 0, 0));
        salvarAposta(lider.apostador(), opcao, "50.00", "2.50", null, StatusAposta.PERDIDA,
                LocalDateTime.of(2024, 6, 15, 18, 0, 0));
        salvarAposta(lider.apostador(), opcao, "300.00", "2.50", null, StatusAposta.PENDENTE,
                LocalDateTime.of(2024, 6, 20, 10, 0, 0));
        salvarAposta(lider.apostador(), opcao, "400.00", "2.50", null, StatusAposta.ANULADA,
                LocalDateTime.of(2024, 6, 21, 10, 0, 0));
        salvarAposta(lider.apostador(), opcao, "10.00", "5.00", "50.00", StatusAposta.GANHA,
                LocalDateTime.of(2024, 7, 1, 0, 0, 0));

        // Segundo lugar: aposta ganha no último segundo do período [inicio, fim] => lucro +40.00
        salvarAposta(meio.apostador(), opcao, "40.00", "2.00", "80.00", StatusAposta.GANHA,
                LocalDateTime.of(2024, 6, 30, 23, 59, 59));

        // Apenas perdidas: premio == null deve produzir lucro negativo (-75.00), não null
        salvarAposta(negativo.apostador(), opcao, "50.00", "2.00", null, StatusAposta.PERDIDA,
                LocalDateTime.of(2024, 6, 1, 0, 0, 0));
        salvarAposta(negativo.apostador(), opcao, "25.00", "2.00", null, StatusAposta.PERDIDA,
                LocalDateTime.of(2024, 6, 18, 14, 0, 0));

        // Somente PENDENTE e ANULADA: não deve aparecer no ranking
        salvarAposta(ignorado.apostador(), opcao, "100.00", "2.00", null, StatusAposta.PENDENTE,
                LocalDateTime.of(2024, 6, 12, 10, 0, 0));
        salvarAposta(ignorado.apostador(), opcao, "80.00", "2.00", null, StatusAposta.ANULADA,
                LocalDateTime.of(2024, 6, 13, 10, 0, 0));

        SessaoAutenticada sessaoUser = autenticar(lider.email(), "aposta123");

        // Página 0 (size=2)
        MvcResult page0Result = mockMvc.perform(get("/api/ranking")
                        .session(sessaoUser.session())
                        .param("inicio", "2024-06-01")
                        .param("fim", "2024-06-30")
                        .param("page", "0")
                        .param("size", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)))
                .andExpect(jsonPath("$.content[*].posicao", contains(1, 2)))
                .andExpect(jsonPath("$.totalElements", is(3)))
                .andExpect(jsonPath("$.totalPages", is(2)))
                .andReturn();

        PageDTO<RankingItemResponseDTO> page0 = lerPaginaRanking(page0Result);
        RankingItemResponseDTO primeiro = page0.content().get(0);
        assertThat(primeiro.posicao()).isEqualTo(1);
        assertThat(primeiro.apostadorId()).isEqualTo(lider.apostador().getId());
        assertThat(primeiro.totalApostado()).isEqualByComparingTo("150.00");
        assertThat(primeiro.totalPremios()).isEqualByComparingTo("250.00");
        assertThat(primeiro.lucro()).isEqualByComparingTo("100.00");
        assertThat(primeiro.quantidadeApostas()).isEqualTo(2L);

        RankingItemResponseDTO segundo = page0.content().get(1);
        assertThat(segundo.posicao()).isEqualTo(2);
        assertThat(segundo.apostadorId()).isEqualTo(meio.apostador().getId());
        assertThat(segundo.totalApostado()).isEqualByComparingTo("40.00");
        assertThat(segundo.totalPremios()).isEqualByComparingTo("80.00");
        assertThat(segundo.lucro()).isEqualByComparingTo("40.00");
        assertThat(segundo.quantidadeApostas()).isEqualTo(1L);

        // Página 1 (size=2): posição deve continuar em 3 e lucro deve ser -75.00
        MvcResult page1Result = mockMvc.perform(get("/api/ranking")
                        .session(sessaoUser.session())
                        .param("inicio", "2024-06-01")
                        .param("fim", "2024-06-30")
                        .param("page", "1")
                        .param("size", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.totalElements", is(3)))
                .andExpect(jsonPath("$.totalPages", is(2)))
                .andReturn();

        PageDTO<RankingItemResponseDTO> page1 = lerPaginaRanking(page1Result);
        RankingItemResponseDTO terceiro = page1.content().get(0);
        assertThat(terceiro.posicao()).isEqualTo(3);
        assertThat(terceiro.apostadorId()).isEqualTo(negativo.apostador().getId());
        assertThat(terceiro.totalApostado()).isEqualByComparingTo("75.00");
        assertThat(terceiro.totalPremios()).isEqualByComparingTo("0.00");
        assertThat(terceiro.lucro()).isEqualByComparingTo("-75.00");
        assertThat(terceiro.quantidadeApostas()).isEqualTo(2L);
    }

    @Test
    void deveDesempatarPorMaiorTotalDePremiosQuandoLucroForIgual() throws Exception {
        Evento evento = criarEventoNoBanco(StatusEvento.ENCERRADO, LocalDateTime.of(2024, 5, 10, 15, 0));
        OpcaoAposta opcao = criarOpcaoNoBanco(evento, "Empate", new BigDecimal("2.00"));

        ApostadorFixture menorPremio = criarApostadorComUsuario("Empate Menor Premio");
        ApostadorFixture maiorPremio = criarApostadorComUsuario("Empate Maior Premio");

        // Ambos com lucro = +50.00, mas maiorPremio tem totalPremios = 150.00 vs 100.00
        salvarAposta(menorPremio.apostador(), opcao, "50.00", "2.00", "100.00", StatusAposta.GANHA,
                LocalDateTime.of(2024, 5, 10, 12, 0));
        salvarAposta(maiorPremio.apostador(), opcao, "100.00", "1.50", "150.00", StatusAposta.GANHA,
                LocalDateTime.of(2024, 5, 10, 12, 5));

        SessaoAutenticada sessaoAdmin = autenticar("admin", "admin123");
        MvcResult result = mockMvc.perform(get("/api/ranking")
                        .session(sessaoAdmin.session())
                        .param("inicio", "2024-05-01")
                        .param("fim", "2024-05-31"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)))
                .andReturn();

        PageDTO<RankingItemResponseDTO> pagina = lerPaginaRanking(result);
        assertThat(pagina.content())
                .extracting(RankingItemResponseDTO::apostadorId)
                .containsExactly(maiorPremio.apostador().getId(), menorPremio.apostador().getId());
        assertThat(pagina.content())
                .extracting(RankingItemResponseDTO::posicao)
                .containsExactly(1, 2);
    }

    @Test
    void deveUsarMesCorrenteComoPeriodoPadraoQuandoInicioEFimForemOmitidos() throws Exception {
        LocalDate hoje = LocalDate.now();
        LocalDate inicioMes = hoje.withDayOfMonth(1);
        LocalDate fimMes = hoje.withDayOfMonth(hoje.lengthOfMonth());

        Evento evento = criarEventoNoBanco(StatusEvento.ENCERRADO, inicioMes.atTime(9, 0));
        OpcaoAposta opcao = criarOpcaoNoBanco(evento, "Vitória", new BigDecimal("2.00"));

        ApostadorFixture noMes = criarApostadorComUsuario("No Mes Atual");
        ApostadorFixture foraDoMes = criarApostadorComUsuario("Fora Do Mes");

        // Aposta dentro do mês corrente (independente do dia do mês)
        salvarAposta(noMes.apostador(), opcao, "100.00", "51.00", "5100.00", StatusAposta.GANHA,
                inicioMes.atTime(0, 1));
        // Apostas estritamente fora do mês corrente (mês anterior e próximo mês)
        salvarAposta(foraDoMes.apostador(), opcao, "50.00", "2.00", "100.00", StatusAposta.GANHA,
                inicioMes.minusDays(1).atTime(23, 59, 59));
        salvarAposta(foraDoMes.apostador(), opcao, "50.00", "2.00", "100.00", StatusAposta.GANHA,
                fimMes.plusDays(1).atTime(0, 0, 0));

        SessaoAutenticada sessaoUser = autenticar(noMes.email(), "aposta123");
        MvcResult result = mockMvc.perform(get("/api/ranking")
                        .session(sessaoUser.session())
                        .param("size", "100"))
                .andExpect(status().isOk())
                .andReturn();

        PageDTO<RankingItemResponseDTO> pagina = lerPaginaRanking(result);
        List<RankingItemResponseDTO> itens = pagina.content();

        assertThat(itens).isNotEmpty();
        assertThat(itens)
                .filteredOn(i -> i.apostadorId().equals(noMes.apostador().getId()))
                .singleElement()
                .satisfies(item -> {
                    assertThat(item.totalApostado()).isEqualByComparingTo("100.00");
                    assertThat(item.totalPremios()).isEqualByComparingTo("5100.00");
                    assertThat(item.lucro()).isEqualByComparingTo("5000.00");
                    assertThat(item.quantidadeApostas()).isEqualTo(1L);
                });

        assertThat(itens)
                .extracting(RankingItemResponseDTO::apostadorId)
                .doesNotContain(foraDoMes.apostador().getId());

        for (int i = 0; i < itens.size(); i++) {
            assertThat(itens.get(i).posicao()).isEqualTo(i + 1);
            if (i > 0) {
                assertThat(itens.get(i - 1).lucro()).isGreaterThanOrEqualTo(itens.get(i).lucro());
            }
        }
    }

    @Test
    void deveRetornar400QuandoInicioForPosteriorAFimOuFormatoDeDataForInvalido() throws Exception {
        SessaoAutenticada sessaoAdmin = autenticar("admin", "admin123");

        mockMvc.perform(get("/api/ranking")
                        .session(sessaoAdmin.session())
                        .param("inicio", "2026-12-20")
                        .param("fim", "2026-12-10"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)))
                .andExpect(jsonPath("$.mensagem", is("A data de início não pode ser posterior à data de fim")))
                .andExpect(jsonPath("$.campos", empty()));

        for (String param : List.of("inicio", "fim")) {
            mockMvc.perform(get("/api/ranking")
                            .session(sessaoAdmin.session())
                            .param(param, "data-invalida"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.status", is(400)))
                    .andExpect(jsonPath("$.mensagem", not(empty())))
                    .andExpect(jsonPath("$.campos", empty()));
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"2026-13-01", "2026-02-30", "31-12-2026"})
    void deveRetornar400ParaDatasInvalidasNoParametroInicio(String dataInvalida) throws Exception {
        SessaoAutenticada sessaoAdmin = autenticar("admin", "admin123");

        mockMvc.perform(get("/api/ranking")
                        .session(sessaoAdmin.session())
                        .param("inicio", dataInvalida))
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
    void deveRetornar400ParaParametrosDePaginacaoInvalidos(String param, String valor) throws Exception {
        SessaoAutenticada sessaoAdmin = autenticar("admin", "admin123");

        mockMvc.perform(get("/api/ranking")
                        .session(sessaoAdmin.session())
                        .param(param, valor))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)))
                .andExpect(jsonPath("$.mensagem", is("Erro de validação nos parâmetros da requisição")))
                .andExpect(jsonPath("$.campos", hasSize(1)))
                .andExpect(jsonPath("$.campos[0].campo", is(param)));
    }

    private PageDTO<RankingItemResponseDTO> lerPaginaRanking(MvcResult result) throws Exception {
        return objectMapper.readValue(
                result.getResponse().getContentAsString(),
                new TypeReference<PageDTO<RankingItemResponseDTO>>() {});
    }

    private Aposta salvarAposta(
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

    private ApostadorFixture criarApostadorComUsuario(String nomeBase) {
        String sufixo = UUID.randomUUID().toString().substring(0, 8);
        String email = "rank." + sufixo + "@cassino.com";
        Apostador apostador = apostadorRepository.save(new Apostador(
                nomeBase + " " + sufixo,
                email,
                LocalDate.of(1995, 5, 15),
                BigDecimal.ZERO.setScale(2)));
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
                "Evento Ranking " + UUID.randomUUID().toString().substring(0, 6),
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
