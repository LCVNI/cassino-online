package com.uneb.lp3.cassino.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.reset;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.uneb.lp3.cassino.dto.AuthUserResponseDTO;
import com.uneb.lp3.cassino.dto.CsrfResponseDTO;
import com.uneb.lp3.cassino.dto.DepositoRequestDTO;
import com.uneb.lp3.cassino.dto.TransacaoResponseDTO;
import com.uneb.lp3.cassino.enums.Role;
import com.uneb.lp3.cassino.enums.TipoTransacao;
import com.uneb.lp3.cassino.model.Apostador;
import com.uneb.lp3.cassino.model.AppUser;
import com.uneb.lp3.cassino.model.Transacao;
import com.uneb.lp3.cassino.repository.ApostadorRepository;
import com.uneb.lp3.cassino.repository.AppUserRepository;
import com.uneb.lp3.cassino.repository.TransacaoRepository;
import com.uneb.lp3.cassino.service.CarteiraService;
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
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest
@AutoConfigureMockMvc
class CarteiraControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private ApostadorRepository apostadorRepository;

    @Autowired
    private AppUserRepository appUserRepository;

    @MockitoSpyBean
    private TransacaoRepository transacaoRepository;

    @Autowired
    private CarteiraService carteiraService;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private final List<Long> transacoesCriadas = new ArrayList<>();
    private final List<Long> apostadoresCriados = new ArrayList<>();

    @AfterEach
    void limparFixtures() {
        reset(transacaoRepository);
        if (!transacoesCriadas.isEmpty()) {
            transacaoRepository.deleteAllById(transacoesCriadas);
            transacoesCriadas.clear();
        }
        if (!apostadoresCriados.isEmpty()) {
            for (Long apostadorId : apostadoresCriados) {
                List<Transacao> remanescentes = transacaoRepository.findAll().stream()
                        .filter(t -> t.getApostador() != null && apostadorId.equals(t.getApostador().getId()))
                        .toList();
                if (!remanescentes.isEmpty()) {
                    transacaoRepository.deleteAll(remanescentes);
                }
                appUserRepository.findByApostadorId(apostadorId).ifPresent(appUserRepository::delete);
            }
            apostadorRepository.deleteAll(apostadorRepository.findAllById(apostadoresCriados));
            apostadoresCriados.clear();
        }
    }

    @Test
    void deveRetornar401SemAutenticacaoE403SemCsrfEmEndpointsDaCarteira() throws Exception {
        ApostadorFixture fixture = criarApostadorComUsuario("auth");
        CsrfState csrfAnonimo = obterCsrf(null);

        mockMvc.perform(post("/api/apostadores/{id}/depositos", fixture.apostador().getId())
                        .cookie(csrfAnonimo.cookie())
                        .header(csrfAnonimo.headerName(), csrfAnonimo.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"valor\": 50.00}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status", is(401)))
                .andExpect(jsonPath("$.mensagem", is("Autenticação necessária")));

        mockMvc.perform(get("/api/apostadores/{id}/transacoes", fixture.apostador().getId()))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status", is(401)))
                .andExpect(jsonPath("$.mensagem", is("Autenticação necessária")));

        SessaoAutenticada sessaoUser = autenticar(fixture.email(), "aposta123");
        mockMvc.perform(post("/api/apostadores/{id}/depositos", fixture.apostador().getId())
                        .session(sessaoUser.session())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"valor\": 50.00}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status", is(403)))
                .andExpect(jsonPath("$.mensagem", is("Acesso negado")));
    }

    @Test
    void deveDepositarCumulativamenteComoProprioUserEAdminIncluindoLimiteExatoEBloquearExclusao() throws Exception {
        ApostadorFixture fixture = criarApostadorComUsuario("deposito");
        SessaoAutenticada sessaoUser = autenticar(fixture.email(), "aposta123");

        // Primeiro depósito pelo próprio USER (150.50)
        MvcResult dep1Result = mockMvc.perform(comAutenticacaoECsrf(
                        post("/api/apostadores/{id}/depositos", fixture.apostador().getId()), sessaoUser)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"valor\": 150.5}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id", notNullValue()))
                .andExpect(jsonPath("$.apostadorId", is(fixture.apostador().getId().intValue())))
                .andExpect(jsonPath("$.apostaId", nullValue()))
                .andExpect(jsonPath("$.tipo", is("DEPOSITO")))
                .andExpect(jsonPath("$.dataHora", notNullValue()))
                .andReturn();

        TransacaoResponseDTO dep1 = objectMapper.readValue(
                dep1Result.getResponse().getContentAsString(), TransacaoResponseDTO.class);
        transacoesCriadas.add(dep1.id());
        assertThat(dep1.valor()).isEqualByComparingTo("150.50");
        assertThat(dep1.saldoApos()).isEqualByComparingTo("150.50");

        // Segundo depósito pelo ADMIN no limite exato (10000.00)
        SessaoAutenticada sessaoAdmin = autenticar("admin", "admin123");
        MvcResult dep2Result = mockMvc.perform(comAutenticacaoECsrf(
                        post("/api/apostadores/{id}/depositos", fixture.apostador().getId()), sessaoAdmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"valor\": 10000.00}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.tipo", is("DEPOSITO")))
                .andReturn();

        TransacaoResponseDTO dep2 = objectMapper.readValue(
                dep2Result.getResponse().getContentAsString(), TransacaoResponseDTO.class);
        transacoesCriadas.add(dep2.id());
        assertThat(dep2.valor()).isEqualByComparingTo("10000.00");
        assertThat(dep2.saldoApos()).isEqualByComparingTo("10150.50");

        Apostador atualizado = apostadorRepository.findById(fixture.apostador().getId()).orElseThrow();
        assertThat(atualizado.getSaldo()).isEqualByComparingTo("10150.50");

        // Após possuir transações, DELETE /api/apostadores/{id} deve retornar 409 Conflict
        mockMvc.perform(comAutenticacaoECsrf(
                        delete("/api/apostadores/{id}", fixture.apostador().getId()), sessaoAdmin))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status", is(409)))
                .andExpect(jsonPath("$.mensagem",
                        is("Não é possível excluir um apostador que possui apostas ou transações vinculadas")));
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "0.00", "-50.00", "10.123", "null"})
    void deveRetornar400ParaValoresDeDepositoInvalidos(String valorJson) throws Exception {
        ApostadorFixture fixture = criarApostadorComUsuario("dep400");
        SessaoAutenticada sessaoUser = autenticar(fixture.email(), "aposta123");

        String body = """
                { "valor": %s }
                """.formatted(valorJson);

        mockMvc.perform(comAutenticacaoECsrf(
                        post("/api/apostadores/{id}/depositos", fixture.apostador().getId()), sessaoUser)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)))
                .andExpect(jsonPath("$.mensagem", is("Erro de validação nos dados enviados")))
                .andExpect(jsonPath("$.campos[*].campo", hasItem("valor")));
    }

    @Test
    void deveRetornar409AoDepositarAcimaDeDezMilReaisSemAlterarSaldo() throws Exception {
        ApostadorFixture fixture = criarApostadorComUsuario("dep409");
        SessaoAutenticada sessaoUser = autenticar(fixture.email(), "aposta123");

        long totalTransacoesAntes = transacaoRepository.count();

        mockMvc.perform(comAutenticacaoECsrf(
                        post("/api/apostadores/{id}/depositos", fixture.apostador().getId()), sessaoUser)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new DepositoRequestDTO(new BigDecimal("10000.01")))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status", is(409)))
                .andExpect(jsonPath("$.mensagem", is("O valor máximo por depósito é de R$ 10.000,00")))
                .andExpect(jsonPath("$.campos", empty()));

        Apostador semAlteracao = apostadorRepository.findById(fixture.apostador().getId()).orElseThrow();
        assertThat(semAlteracao.getSaldo()).isEqualByComparingTo("0.00");
        assertThat(transacaoRepository.count()).isEqualTo(totalTransacoesAntes);
    }

    @Test
    void deveRetornar403QuandoUserTentarDepositarOuConsultarExtratoDeOutroApostador() throws Exception {
        ApostadorFixture userA = criarApostadorComUsuario("crossA");
        ApostadorFixture userB = criarApostadorComUsuario("crossB");
        SessaoAutenticada sessaoA = autenticar(userA.email(), "aposta123");

        mockMvc.perform(comAutenticacaoECsrf(
                        post("/api/apostadores/{id}/depositos", userB.apostador().getId()), sessaoA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"valor\": 100.00}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status", is(403)))
                .andExpect(jsonPath("$.mensagem", is("Acesso negado")));

        mockMvc.perform(get("/api/apostadores/{id}/transacoes", userB.apostador().getId())
                        .session(sessaoA.session()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status", is(403)))
                .andExpect(jsonPath("$.mensagem", is("Acesso negado")));
    }

    @Test
    void deveRetornar404QuandoAdminAcessarCarteiraDeApostadorInexistente() throws Exception {
        SessaoAutenticada sessaoAdmin = autenticar("admin", "admin123");

        mockMvc.perform(comAutenticacaoECsrf(post("/api/apostadores/99999/depositos"), sessaoAdmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"valor\": 100.00}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status", is(404)))
                .andExpect(jsonPath("$.mensagem", is("Registro não encontrado com o id: 99999")));

        mockMvc.perform(get("/api/apostadores/99999/transacoes").session(sessaoAdmin.session()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status", is(404)))
                .andExpect(jsonPath("$.mensagem", is("Registro não encontrado com o id: 99999")));
    }

    @Test
    void deveFazerRollbackDoSaldoQuandoPersistenciaDeTransacaoFalhar() {
        ApostadorFixture fixture = criarApostadorComUsuario("rollback");
        doThrow(new RuntimeException("Erro simulado ao gravar transação"))
                .when(transacaoRepository).save(any(Transacao.class));

        assertThatThrownBy(() -> carteiraService.registrarTransacao(
                fixture.apostador().getId(), TipoTransacao.DEPOSITO, new BigDecimal("250.00"), null))
                .isInstanceOf(RuntimeException.class);

        reset(transacaoRepository);
        Apostador aposRollback = apostadorRepository.findById(fixture.apostador().getId()).orElseThrow();
        assertThat(aposRollback.getSaldo()).isEqualByComparingTo("0.00");
        assertThat(transacaoRepository.existsByApostadorId(fixture.apostador().getId())).isFalse();
    }

    @Test
    void deveDetectarConflitoDeConcorrenciaViaVersionEManterConsistencia() {
        ApostadorFixture fixture = criarApostadorComUsuario("concorrencia");
        Long id = fixture.apostador().getId();

        Apostador copia1 = apostadorRepository.findById(id).orElseThrow();
        Apostador copia2 = apostadorRepository.findById(id).orElseThrow();

        Transacao primeira = carteiraService.registrarTransacao(
                copia1, TipoTransacao.DEPOSITO, new BigDecimal("100.00"), null);
        transacoesCriadas.add(primeira.getId());

        assertThatThrownBy(() -> carteiraService.registrarTransacao(
                copia2, TipoTransacao.DEPOSITO, new BigDecimal("50.00"), null))
                .isInstanceOf(ObjectOptimisticLockingFailureException.class);

        Apostador noBanco = apostadorRepository.findById(id).orElseThrow();
        assertThat(noBanco.getSaldo()).isEqualByComparingTo("100.00");
        List<Transacao> extrato = transacaoRepository.buscarExtrato(
                id, null, null, null, org.springframework.data.domain.Pageable.unpaged()).getContent();
        assertThat(extrato).hasSize(1);
    }

    @Test
    void deveListarExtratoOrdenadoDecrescenteComFiltrosPorTipoEPeriodoExclusivo() throws Exception {
        ApostadorFixture fixture = criarApostadorComUsuario("extrato");
        Apostador apostador = fixture.apostador();
        SessaoAutenticada sessaoUser = autenticar(fixture.email(), "aposta123");

        Transacao t1 = salvarTransacao(apostador, null, TipoTransacao.DEPOSITO, "100.00", "100.00",
                LocalDateTime.of(2026, 12, 10, 9, 0, 0));
        Transacao t2 = salvarTransacao(apostador, 10L, TipoTransacao.APOSTA, "30.00", "70.00",
                LocalDateTime.of(2026, 12, 11, 14, 30, 0));
        Transacao t3 = salvarTransacao(apostador, 10L, TipoTransacao.PREMIO, "60.00", "130.00",
                LocalDateTime.of(2026, 12, 11, 23, 59, 59));
        // Exatamente às 00:00:00 do dia seguinte: não deve vazar para fim=2026-12-11
        Transacao t4 = salvarTransacao(apostador, null, TipoTransacao.DEPOSITO, "20.00", "150.00",
                LocalDateTime.of(2026, 12, 12, 0, 0, 0));

        // Ordem decrescente completa + paginação
        mockMvc.perform(get("/api/apostadores/{id}/transacoes", apostador.getId())
                        .session(sessaoUser.session())
                        .param("page", "0")
                        .param("size", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)))
                .andExpect(jsonPath("$.content[*].id", contains(t4.getId().intValue(), t3.getId().intValue())))
                .andExpect(jsonPath("$.totalElements", is(4)))
                .andExpect(jsonPath("$.totalPages", is(2)));

        // Filtro por tipo
        mockMvc.perform(get("/api/apostadores/{id}/transacoes", apostador.getId())
                        .session(sessaoUser.session())
                        .param("tipo", "DEPOSITO"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].id", contains(t4.getId().intValue(), t1.getId().intValue())))
                .andExpect(jsonPath("$.totalElements", is(2)));

        // Filtro por período: fim=2026-12-11 não deve incluir t4 (2026-12-12T00:00:00)
        mockMvc.perform(get("/api/apostadores/{id}/transacoes", apostador.getId())
                        .session(sessaoUser.session())
                        .param("inicio", "2026-12-11")
                        .param("fim", "2026-12-11"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].id", contains(t3.getId().intValue(), t2.getId().intValue())))
                .andExpect(jsonPath("$.totalElements", is(2)));

        // Filtro combinado tipo + período
        mockMvc.perform(get("/api/apostadores/{id}/transacoes", apostador.getId())
                        .session(sessaoUser.session())
                        .param("tipo", "APOSTA")
                        .param("inicio", "2026-12-10")
                        .param("fim", "2026-12-11"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].id", is(t2.getId().intValue())))
                .andExpect(jsonPath("$.content[0].apostaId", is(10)));
    }

    @Test
    void deveRetornar400ParaPeriodoOuTipoInvalidoEmListarExtrato() throws Exception {
        ApostadorFixture fixture = criarApostadorComUsuario("ext400");
        SessaoAutenticada sessaoUser = autenticar(fixture.email(), "aposta123");

        mockMvc.perform(get("/api/apostadores/{id}/transacoes", fixture.apostador().getId())
                        .session(sessaoUser.session())
                        .param("inicio", "2026-12-20")
                        .param("fim", "2026-12-10"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)))
                .andExpect(jsonPath("$.mensagem", is("A data de início não pode ser posterior à data de fim")));

        mockMvc.perform(get("/api/apostadores/{id}/transacoes", fixture.apostador().getId())
                        .session(sessaoUser.session())
                        .param("tipo", "INVALIDO"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)))
                .andExpect(jsonPath("$.mensagem", not(empty())));
    }

    @ParameterizedTest
    @CsvSource({
        "page, -1",
        "size, 0",
        "size, 101"
    })
    void deveRetornar400ParaPaginacaoInvalidaEmListarExtrato(String param, String valor) throws Exception {
        ApostadorFixture fixture = criarApostadorComUsuario("pag400");
        SessaoAutenticada sessaoUser = autenticar(fixture.email(), "aposta123");

        mockMvc.perform(get("/api/apostadores/{id}/transacoes", fixture.apostador().getId())
                        .session(sessaoUser.session())
                        .param(param, valor))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)))
                .andExpect(jsonPath("$.mensagem", is("Erro de validação nos parâmetros da requisição")))
                .andExpect(jsonPath("$.campos", hasSize(1)))
                .andExpect(jsonPath("$.campos[0].campo", is(param)));
    }

    private Transacao salvarTransacao(
            Apostador apostador,
            Long apostaId,
            TipoTransacao tipo,
            String valor,
            String saldoApos,
            LocalDateTime dataHora) {
        Transacao t = transacaoRepository.save(new Transacao(
                apostador,
                apostaId,
                tipo,
                new BigDecimal(valor),
                new BigDecimal(saldoApos),
                dataHora));
        transacoesCriadas.add(t.getId());
        return t;
    }

    private ApostadorFixture criarApostadorComUsuario(String prefixo) {
        String email = prefixo + "." + UUID.randomUUID().toString().substring(0, 8) + "@cassino.com";
        Apostador apostador = apostadorRepository.save(new Apostador(
                "Apostador " + prefixo,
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
