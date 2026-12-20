package com.uneb.lp3.cassino.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.uneb.lp3.cassino.dto.AuthUserResponseDTO;
import com.uneb.lp3.cassino.dto.CsrfResponseDTO;
import com.uneb.lp3.cassino.enums.Role;
import com.uneb.lp3.cassino.model.Apostador;
import com.uneb.lp3.cassino.model.AppUser;
import com.uneb.lp3.cassino.repository.ApostadorRepository;
import com.uneb.lp3.cassino.repository.AppUserRepository;
import jakarta.servlet.http.Cookie;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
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
class SecurityIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private ApostadorRepository apostadorRepository;

    @Autowired
    private AppUserRepository appUserRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Value("${server.servlet.session.timeout}")
    private Duration sessionTimeout;

    private final List<Long> apostadoresTemporarios = new ArrayList<>();

    @AfterEach
    void limparFixtures() {
        if (!apostadoresTemporarios.isEmpty()) {
            for (Long apostadorId : apostadoresTemporarios) {
                appUserRepository.findByApostadorId(apostadorId).ifPresent(appUserRepository::delete);
            }
            apostadorRepository.deleteAll(apostadorRepository.findAllById(apostadoresTemporarios));
            apostadoresTemporarios.clear();
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"/api/eventos", "/api/apostadores", "/api/hello"})
    void deveRetornar401JsonSemRedirectParaRotasProtegidasSemAutenticacao(String rota) throws Exception {
        mockMvc.perform(get(rota))
                .andExpect(status().isUnauthorized())
                .andExpect(header().doesNotExist("Location"))
                .andExpect(jsonPath("$.status", is(401)))
                .andExpect(jsonPath("$.mensagem", is("Autenticação necessária")))
                .andExpect(jsonPath("$.campos", empty()));
    }

    @Test
    void deveRetornarCsrfCookieETokenCorrespondenteEmGetAuthCsrf() throws Exception {
        MvcResult result = mockMvc.perform(get("/api/auth/csrf"))
                .andExpect(status().isOk())
                .andExpect(cookie().exists("XSRF-TOKEN"))
                .andExpect(jsonPath("$.token", not(empty())))
                .andExpect(jsonPath("$.headerName", is("X-XSRF-TOKEN")))
                .andExpect(jsonPath("$.parameterName", is("_csrf")))
                .andReturn();

        CsrfResponseDTO csrf = objectMapper.readValue(
                result.getResponse().getContentAsString(), CsrfResponseDTO.class);
        Cookie cookieXsrf = result.getResponse().getCookie("XSRF-TOKEN");

        assertThat(cookieXsrf).isNotNull();
        assertThat(cookieXsrf.getValue()).isEqualTo(csrf.token());
        assertThat(cookieXsrf.isHttpOnly()).isFalse();
    }

    @Test
    void deveRetornarAutenticadoFalseQuandoNaoAutenticadoEmGetAuthMe() throws Exception {
        mockMvc.perform(get("/api/auth/me"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.autenticado", is(false)))
                .andExpect(jsonPath("$.username", nullValue()))
                .andExpect(jsonPath("$.role", nullValue()))
                .andExpect(jsonPath("$.apostadorId", nullValue()));
    }

    @Test
    void deveRetornar403AoTentarLoginSemTokenCsrf() throws Exception {
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .param("username", "admin")
                        .param("password", "admin123"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status", is(403)))
                .andExpect(jsonPath("$.mensagem", is("Acesso negado")));
    }

    @Test
    void deveRetornar401JsonSemRedirectAoTentarLoginComCredenciaisInvalidas() throws Exception {
        CsrfState csrf = obterCsrf(null);

        mockMvc.perform(post("/api/auth/login")
                        .cookie(csrf.cookie())
                        .header(csrf.headerName(), csrf.token())
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .param("username", "admin")
                        .param("password", "senha-errada"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().doesNotExist("Location"))
                .andExpect(jsonPath("$.status", is(401)))
                .andExpect(jsonPath("$.mensagem", is("Usuário ou senha inválidos")))
                .andExpect(jsonPath("$.campos", empty()));
    }

    @Test
    void deveAutenticarAdminRotacionarCsrfCriarSessao30MinutosERefletirEmAuthMe() throws Exception {
        CsrfState csrfAntes = obterCsrf(null);

        MvcResult loginResult = mockMvc.perform(post("/api/auth/login")
                        .cookie(csrfAntes.cookie())
                        .header(csrfAntes.headerName(), csrfAntes.token())
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .param("username", "admin")
                        .param("password", "admin123"))
                .andExpect(status().isOk())
                .andExpect(cookie().exists("XSRF-TOKEN"))
                .andExpect(jsonPath("$.autenticado", is(true)))
                .andExpect(jsonPath("$.username", is("admin")))
                .andExpect(jsonPath("$.role", is("ADMIN")))
                .andExpect(jsonPath("$.apostadorId", nullValue()))
                .andReturn();

        Cookie xsrfRotacionado = Arrays.stream(loginResult.getResponse().getCookies())
                .filter(c -> "XSRF-TOKEN".equals(c.getName()))
                .reduce((primeiro, segundo) -> segundo)
                .orElse(null);
        assertThat(xsrfRotacionado).isNotNull();
        assertThat(xsrfRotacionado.getValue()).isNotBlank();
        assertThat(xsrfRotacionado.getValue()).isNotEqualTo(csrfAntes.token());

        MockHttpSession session = (MockHttpSession) loginResult.getRequest().getSession(false);
        assertThat(session).isNotNull();
        assertThat(session.isInvalid()).isFalse();
        assertThat(sessionTimeout).isEqualTo(Duration.ofMinutes(30));
        assertThat(sessionTimeout.toSeconds()).isEqualTo(1800L);

        mockMvc.perform(get("/api/auth/me").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.autenticado", is(true)))
                .andExpect(jsonPath("$.username", is("admin")))
                .andExpect(jsonPath("$.role", is("ADMIN")))
                .andExpect(jsonPath("$.apostadorId", nullValue()));
    }

    @Test
    void deveAutenticarUserFazerLogoutInvalidarSessaoERetornar401EmRequisicaoSeguinte() throws Exception {
        SessaoAutenticada sessaoUser = autenticar("maria.silva@email.com", "aposta123");

        assertThat(sessaoUser.usuario().autenticado()).isTrue();
        assertThat(sessaoUser.usuario().username()).isEqualTo("maria.silva@email.com");
        assertThat(sessaoUser.usuario().role()).isEqualTo(Role.USER);
        assertThat(sessaoUser.usuario().apostadorId()).isNotNull();

        mockMvc.perform(get("/api/auth/me").session(sessaoUser.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.autenticado", is(true)))
                .andExpect(jsonPath("$.username", is("maria.silva@email.com")))
                .andExpect(jsonPath("$.role", is("USER")))
                .andExpect(jsonPath("$.apostadorId", is(sessaoUser.usuario().apostadorId().intValue())));

        MvcResult logoutResult = mockMvc.perform(post("/api/auth/logout")
                        .session(sessaoUser.session())
                        .cookie(sessaoUser.csrf().cookie())
                        .header(sessaoUser.csrf().headerName(), sessaoUser.csrf().token()))
                .andExpect(status().isNoContent())
                .andExpect(cookie().maxAge("JSESSIONID", 0))
                .andExpect(cookie().exists("XSRF-TOKEN"))
                .andReturn();

        Cookie xsrfAposLogout = logoutResult.getResponse().getCookie("XSRF-TOKEN");
        assertThat(xsrfAposLogout).isNotNull();
        assertThat(xsrfAposLogout.getValue()).isNotEqualTo(sessaoUser.csrf().token());
        assertThat(sessaoUser.session().isInvalid()).isTrue();

        mockMvc.perform(get("/api/eventos"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status", is(401)))
                .andExpect(jsonPath("$.mensagem", is("Autenticação necessária")));

        mockMvc.perform(get("/api/auth/me"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.autenticado", is(false)));
    }

    @Test
    void deveAplicarMatrizDeAutorizacaoParaPerfilUser() throws Exception {
        String emailTemp = "user.matriz." + UUID.randomUUID().toString().substring(0, 8) + "@cassino.com";
        Apostador proprio = apostadorRepository.save(new Apostador(
                "Usuario Matriz",
                emailTemp,
                LocalDate.of(1994, 8, 10),
                BigDecimal.ZERO.setScale(2)));
        apostadoresTemporarios.add(proprio.getId());

        appUserRepository.save(new AppUser(
                emailTemp,
                passwordEncoder.encode("aposta123"),
                Role.USER,
                proprio));

        SessaoAutenticada sessaoUser = autenticar(emailTemp, "aposta123");
        Long ownId = sessaoUser.usuario().apostadorId();
        assertThat(ownId).isEqualTo(proprio.getId());
        Long otherId = ownId.equals(1L) ? 2L : 1L;

        // USER pode consultar eventos, opções e seu próprio cadastro
        mockMvc.perform(get("/api/eventos").session(sessaoUser.session()))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/apostadores/{id}", ownId).session(sessaoUser.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id", is(ownId.intValue())))
                .andExpect(jsonPath("$.email", is(emailTemp)));

        String payloadUpdateProprio = """
                {
                  "nome": "Usuario Matriz Atualizado",
                  "email": "%s",
                  "dataNascimento": "1994-08-10"
                }
                """.formatted(emailTemp);

        mockMvc.perform(comAutenticacaoECsrf(put("/api/apostadores/{id}", ownId), sessaoUser)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payloadUpdateProprio))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nome", is("Usuario Matriz Atualizado")));

        // USER recebe 403 Forbidden em rotas administrativas e em dados de outro apostador
        String eventoJson = """
                {
                  "participantes": "Time A x Time B",
                  "modalidade": "Futebol",
                  "dataHoraInicio": "2027-01-10T20:00:00"
                }
                """;
        String opcaoJson = """
                {
                  "descricao": "Vitória A",
                  "odd": 2.10
                }
                """;
        String apostadorJson = """
                {
                  "nome": "Outro Teste",
                  "email": "outro.teste@cassino.com",
                  "dataNascimento": "1995-05-05"
                }
                """;

        List<MockHttpServletRequestBuilder> requisicoesProibidas = List.of(
                comAutenticacaoECsrf(post("/api/eventos"), sessaoUser)
                        .contentType(MediaType.APPLICATION_JSON).content(eventoJson),
                comAutenticacaoECsrf(put("/api/eventos/1"), sessaoUser)
                        .contentType(MediaType.APPLICATION_JSON).content(eventoJson),
                comAutenticacaoECsrf(delete("/api/eventos/1"), sessaoUser),
                comAutenticacaoECsrf(post("/api/eventos/1/opcoes"), sessaoUser)
                        .contentType(MediaType.APPLICATION_JSON).content(opcaoJson),
                comAutenticacaoECsrf(put("/api/opcoes/1"), sessaoUser)
                        .contentType(MediaType.APPLICATION_JSON).content(opcaoJson),
                comAutenticacaoECsrf(delete("/api/opcoes/1"), sessaoUser),
                get("/api/apostadores").session(sessaoUser.session()),
                comAutenticacaoECsrf(post("/api/apostadores"), sessaoUser)
                        .contentType(MediaType.APPLICATION_JSON).content(apostadorJson),
                comAutenticacaoECsrf(delete("/api/apostadores/{id}", otherId), sessaoUser),
                get("/api/apostadores/{id}", otherId).session(sessaoUser.session()),
                comAutenticacaoECsrf(put("/api/apostadores/{id}", otherId), sessaoUser)
                        .contentType(MediaType.APPLICATION_JSON).content(apostadorJson)
        );

        for (MockHttpServletRequestBuilder req : requisicoesProibidas) {
            mockMvc.perform(req)
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.status", is(403)))
                    .andExpect(jsonPath("$.mensagem", is("Acesso negado")))
                    .andExpect(jsonPath("$.campos", empty()));
        }
    }

    @Test
    void deveRegistrarNovoApostadorPublicamenteEPermitirLogin() throws Exception {
        CsrfState csrf = obterCsrf(null);
        String email = "novo." + UUID.randomUUID() + "@cassino.com";
        String body = """
                {
                  "nome": "Novo Apostador",
                  "email": "%s",
                  "dataNascimento": "1999-03-15",
                  "password": "senha123"
                }
                """.formatted(email);

        MvcResult result = mockMvc.perform(post("/api/auth/registro")
                        .cookie(csrf.cookie())
                        .header(csrf.headerName(), csrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.autenticado", is(false)))
                .andExpect(jsonPath("$.username", is(email)))
                .andExpect(jsonPath("$.role", is("USER")))
                .andExpect(jsonPath("$.apostadorId", not(nullValue())))
                .andReturn();

        AuthUserResponseDTO registrado = objectMapper.readValue(
                result.getResponse().getContentAsString(), AuthUserResponseDTO.class);
        apostadoresTemporarios.add(registrado.apostadorId());

        Apostador apostadorSalvo = apostadorRepository.findById(registrado.apostadorId()).orElseThrow();
        assertThat(apostadorSalvo.getSaldo()).isEqualByComparingTo("0.00");

        SessaoAutenticada sessao = autenticar(email, "senha123");
        assertThat(sessao.usuario().autenticado()).isTrue();
        assertThat(sessao.usuario().role()).isEqualTo(Role.USER);
        assertThat(sessao.usuario().apostadorId()).isEqualTo(registrado.apostadorId());
    }

    @Test
    void deveRejeitarRegistroPublicoDeMenorDeIdadeOuEmailDuplicado() throws Exception {
        CsrfState csrf = obterCsrf(null);
        String menorJson = """
                {
                  "nome": "Menor Teste",
                  "email": "menor.%s@cassino.com",
                  "dataNascimento": "%s",
                  "password": "senha123"
                }
                """.formatted(UUID.randomUUID(), LocalDate.now().minusYears(17));

        mockMvc.perform(post("/api/auth/registro")
                        .cookie(csrf.cookie())
                        .header(csrf.headerName(), csrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(menorJson))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.mensagem", is("É necessário ter 18 anos ou mais para se cadastrar")));

        String duplicadoJson = """
                {
                  "nome": "Maria Duplicada",
                  "email": "maria.silva@email.com",
                  "dataNascimento": "1998-05-14",
                  "password": "senha123"
                }
                """;

        mockMvc.perform(post("/api/auth/registro")
                        .cookie(csrf.cookie())
                        .header(csrf.headerName(), csrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(duplicadoJson))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.mensagem", is("E-mail já cadastrado")));
    }

    @Test
    void deveExigirCsrfEValidarCamposNoRegistroPublico() throws Exception {
        String bodyValido = """
                {
                  "nome": "Sem Csrf",
                  "email": "sem.csrf@cassino.com",
                  "dataNascimento": "1998-05-14",
                  "password": "senha123"
                }
                """;

        mockMvc.perform(post("/api/auth/registro")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(bodyValido))
                .andExpect(status().isForbidden());

        CsrfState csrf = obterCsrf(null);
        String bodyInvalido = """
                {
                  "nome": "",
                  "email": "invalido",
                  "dataNascimento": null,
                  "password": "123"
                }
                """;

        mockMvc.perform(post("/api/auth/registro")
                        .cookie(csrf.cookie())
                        .header(csrf.headerName(), csrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(bodyInvalido))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos", not(empty())));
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

    private record CsrfState(String token, String headerName, Cookie cookie) {
    }

    private record SessaoAutenticada(MockHttpSession session, CsrfState csrf, AuthUserResponseDTO usuario) {
    }
}
