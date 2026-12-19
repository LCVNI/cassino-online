package com.uneb.lp3.cassino.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.uneb.lp3.cassino.dto.ApostadorRequestDTO;
import com.uneb.lp3.cassino.dto.ApostadorResponseDTO;
import com.uneb.lp3.cassino.enums.Role;
import com.uneb.lp3.cassino.model.Apostador;
import com.uneb.lp3.cassino.model.AppUser;
import com.uneb.lp3.cassino.repository.ApostadorRepository;
import com.uneb.lp3.cassino.repository.AppUserRepository;
import com.uneb.lp3.cassino.service.VerificadorDependenciasApostador;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest
@AutoConfigureMockMvc
@WithMockUser(username = "admin", roles = {"ADMIN"})
class ApostadorControllerIntegrationTest {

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

    @MockitoBean
    private VerificadorDependenciasApostador verificadorDependenciasApostador;

    private final List<Long> idsCriados = new ArrayList<>();

    @BeforeEach
    void configurarMocks() {
        reset(verificadorDependenciasApostador);
        when(verificadorDependenciasApostador.possuiDependencias(anyLong())).thenReturn(false);
    }

    @AfterEach
    void limparFixtures() {
        if (!idsCriados.isEmpty()) {
            for (Long id : idsCriados) {
                appUserRepository.findByApostadorId(id).ifPresent(appUserRepository::delete);
            }
            apostadorRepository.deleteAll(apostadorRepository.findAllById(idsCriados));
            idsCriados.clear();
        }
    }

    @Test
    void deveListarApostadoresPaginadosComPageDTO() throws Exception {
        criarApostadorViaApi("Paginado Um", emailUnico("pag1"), LocalDate.of(1990, 1, 10));
        criarApostadorViaApi("Paginado Dois", emailUnico("pag2"), LocalDate.of(1991, 2, 11));
        criarApostadorViaApi("Paginado Tres", emailUnico("pag3"), LocalDate.of(1992, 3, 12));

        mockMvc.perform(get("/api/apostadores")
                        .param("page", "0")
                        .param("size", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)))
                .andExpect(jsonPath("$.totalElements", greaterThanOrEqualTo(3)))
                .andExpect(jsonPath("$.totalPages", greaterThanOrEqualTo(2)));
    }

    @Test
    void deveFiltrarApostadoresPorNomeCaseInsensitiveParcialComTrim() throws Exception {
        String token = UUID.randomUUID().toString().substring(0, 8);
        ApostadorResponseDTO a1 = criarApostadorViaApi(
                "Carlos " + token + " Silva", emailUnico("c1"), LocalDate.of(1993, 4, 15));
        ApostadorResponseDTO a2 = criarApostadorViaApi(
                "CARLA " + token + " Souza", emailUnico("c2"), LocalDate.of(1994, 5, 20));
        criarApostadorViaApi(
                "Beatriz Outro " + token, emailUnico("b1"), LocalDate.of(1995, 6, 25));

        mockMvc.perform(get("/api/apostadores")
                        .param("nome", "  carl" + "  "))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].id", hasItem(a1.id().intValue())))
                .andExpect(jsonPath("$.content[*].id", hasItem(a2.id().intValue())));

        mockMvc.perform(get("/api/apostadores")
                        .param("nome", "  " + token.toUpperCase() + "  "))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements", is(3)));
    }

    @ParameterizedTest
    @CsvSource({
        "page, -1",
        "size, 0",
        "size, 101"
    })
    void deveRetornar400QuandoPaginacaoForInvalida(String param, String valor) throws Exception {
        mockMvc.perform(get("/api/apostadores").param(param, valor))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)))
                .andExpect(jsonPath("$.mensagem", is("Erro de validação nos parâmetros da requisição")))
                .andExpect(jsonPath("$.campos", hasSize(1)))
                .andExpect(jsonPath("$.campos[0].campo", is(param)))
                .andExpect(jsonPath("$.campos[0].mensagem", not(empty())));
    }

    @Test
    void deveBuscarApostadorPorIdExistente() throws Exception {
        String email = emailUnico("busca");
        ApostadorResponseDTO criado = criarApostadorViaApi("Mariana Costa", email, LocalDate.of(1996, 7, 14));

        MvcResult result = mockMvc.perform(get("/api/apostadores/{id}", criado.id()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id", is(criado.id().intValue())))
                .andExpect(jsonPath("$.nome", is("Mariana Costa")))
                .andExpect(jsonPath("$.email", is(email)))
                .andExpect(jsonPath("$.dataNascimento", is("1996-07-14")))
                .andExpect(jsonPath("$.limiteDiario", nullValue()))
                .andReturn();

        ApostadorResponseDTO encontrado = lerResposta(result);
        assertThat(encontrado.saldo()).isEqualByComparingTo("0.00");
        assertThat(encontrado.limiteDiario()).isNull();
    }

    @ParameterizedTest
    @ValueSource(longs = {99999L, -1L})
    void deveRetornar404AoBuscarPorIdInexistenteOuNegativo(long id) throws Exception {
        mockMvc.perform(get("/api/apostadores/{id}", id))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status", is(404)))
                .andExpect(jsonPath("$.mensagem", is("Registro não encontrado com o id: " + id)))
                .andExpect(jsonPath("$.campos", empty()));
    }

    @Test
    void deveRetornar400AoBuscarPorIdNaoNumerico() throws Exception {
        mockMvc.perform(get("/api/apostadores/abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)))
                .andExpect(jsonPath("$.mensagem", not(empty())))
                .andExpect(jsonPath("$.campos", empty()));
    }

    @Test
    void deveCriarApostadorComSaldoZeroIgnorandoSaldoEIdEnviadosNoJson() throws Exception {
        String email = emailUnico("saldo");
        String jsonComCamposProtegidos = """
                {
                  "id": 999999,
                  "nome": "  João Pedro  ",
                  "email": "%s",
                  "dataNascimento": "1995-08-22",
                  "saldo": 999999,
                  "limiteDiario": 5000.00,
                  "versao": 5
                }
                """.formatted(email.toUpperCase());

        MvcResult result = mockMvc.perform(post("/api/apostadores")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonComCamposProtegidos))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id", notNullValue()))
                .andExpect(jsonPath("$.id", not(999999)))
                .andExpect(jsonPath("$.nome", is("João Pedro")))
                .andExpect(jsonPath("$.email", is(email)))
                .andExpect(jsonPath("$.dataNascimento", is("1995-08-22")))
                .andReturn();

        String body = result.getResponse().getContentAsString();
        ApostadorResponseDTO criado = lerResposta(result);
        idsCriados.add(criado.id());

        assertThat(criado.saldo()).isEqualByComparingTo("0.00");
        assertThat(criado.saldo().scale()).isEqualTo(2);
        assertThat(criado.limiteDiario()).isNull();
        assertThat(body).contains("\"saldo\":0.00");

        Apostador persistido = apostadorRepository.findById(criado.id()).orElseThrow();
        assertThat(persistido.getSaldo()).isEqualByComparingTo("0.00");
        assertThat(persistido.getLimiteDiario()).isNull();
    }

    @Test
    void deveCriarApostadorNoLimiteExatoDeDezoitoAnosHoje() throws Exception {
        LocalDate aniversario18Anos = LocalDate.now().minusYears(18);
        String email = emailUnico("limite18");
        ApostadorRequestDTO payload = new ApostadorRequestDTO("Lucas Dezoito", email, aniversario18Anos);

        MvcResult result = mockMvc.perform(post("/api/apostadores")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payload)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.dataNascimento", is(aniversario18Anos.toString())))
                .andReturn();

        ApostadorResponseDTO criado = lerResposta(result);
        idsCriados.add(criado.id());
        assertThat(criado.saldo()).isEqualByComparingTo("0.00");
    }

    @Test
    void deveRetornar409AoCriarApostadorMenorDeDezoitoAnos() throws Exception {
        LocalDate quase18 = LocalDate.now().minusYears(18).plusDays(1);
        LocalDate hoje = LocalDate.now();

        for (LocalDate nascimentoMenor : List.of(quase18, hoje)) {
            ApostadorRequestDTO payload = new ApostadorRequestDTO(
                    "Menor Idade", emailUnico("menor"), nascimentoMenor);

            mockMvc.perform(post("/api/apostadores")
                            .with(csrf())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(payload)))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.status", is(409)))
                    .andExpect(jsonPath("$.mensagem", is("É necessário ter 18 anos ou mais para se cadastrar")))
                    .andExpect(jsonPath("$.campos", empty()));
        }
    }

    @Test
    void deveRetornar409AoCriarApostadorComEmailDuplicadoCaseInsensitive() throws Exception {
        String email = emailUnico("duplicado");
        criarApostadorViaApi("Primeiro Cadastro", email, LocalDate.of(1992, 10, 5));

        ApostadorRequestDTO duplicado = new ApostadorRequestDTO(
                "Segundo Cadastro", email.toUpperCase(), LocalDate.of(1990, 1, 1));

        mockMvc.perform(post("/api/apostadores")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(duplicado)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status", is(409)))
                .andExpect(jsonPath("$.mensagem", is("E-mail já cadastrado")))
                .andExpect(jsonPath("$.campos", empty()));
    }

    @Test
    void deveRetornar400AoCriarApostadorComCamposInvalidosNulosOuJsonMalformado() throws Exception {
        ApostadorRequestDTO camposEmBrancoENulo = new ApostadorRequestDTO("   ", " ", null);

        mockMvc.perform(post("/api/apostadores")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(camposEmBrancoENulo)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)))
                .andExpect(jsonPath("$.mensagem", is("Erro de validação nos dados enviados")))
                .andExpect(jsonPath("$.campos[*].campo", hasItem("nome")))
                .andExpect(jsonPath("$.campos[*].campo", hasItem("email")))
                .andExpect(jsonPath("$.campos[*].campo", hasItem("dataNascimento")));

        ApostadorRequestDTO emailInvalidoEDataFutura = new ApostadorRequestDTO(
                "Nome Valido", "email-invalido", LocalDate.now().plusDays(1));

        mockMvc.perform(post("/api/apostadores")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(emailInvalidoEDataFutura)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)))
                .andExpect(jsonPath("$.mensagem", is("Erro de validação nos dados enviados")))
                .andExpect(jsonPath("$.campos", hasSize(2)))
                .andExpect(jsonPath("$.campos[*].campo", containsInAnyOrder("email", "dataNascimento")));

        ApostadorRequestDTO camposNulos = new ApostadorRequestDTO(null, null, null);
        mockMvc.perform(post("/api/apostadores")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(camposNulos)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)))
                .andExpect(jsonPath("$.campos[*].campo", containsInAnyOrder("nome", "email", "dataNascimento")));

        mockMvc.perform(post("/api/apostadores")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{ \"nome\": \"Teste\", "))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)))
                .andExpect(jsonPath("$.mensagem", is("Corpo da requisição inválido ou malformado")))
                .andExpect(jsonPath("$.campos", empty()));
    }

    @Test
    void deveAtualizarApostadorPreservandoSaldoOriginalEIgnorandoSaldoEnviado() throws Exception {
        String emailOriginal = emailUnico("orig");
        Apostador apostadorInicial = new Apostador(
                "Nome Antigo",
                emailOriginal,
                LocalDate.of(1990, 1, 10),
                new BigDecimal("50.00"));
        apostadorInicial.setLimiteDiario(new BigDecimal("200.00"));
        Apostador existente = apostadorRepository.save(apostadorInicial);
        idsCriados.add(existente.getId());

        String novoEmail = emailUnico("novo");
        String payloadAtualizacao = """
                {
                  "nome": "  Nome Atualizado  ",
                  "email": "%s",
                  "dataNascimento": "1991-02-20",
                  "saldo": 999999,
                  "limiteDiario": 999999
                }
                """.formatted(novoEmail.toUpperCase());

        MvcResult result = mockMvc.perform(put("/api/apostadores/{id}", existente.getId())
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payloadAtualizacao))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id", is(existente.getId().intValue())))
                .andExpect(jsonPath("$.nome", is("Nome Atualizado")))
                .andExpect(jsonPath("$.email", is(novoEmail)))
                .andExpect(jsonPath("$.dataNascimento", is("1991-02-20")))
                .andReturn();

        ApostadorResponseDTO atualizado = lerResposta(result);
        assertThat(atualizado.saldo()).isEqualByComparingTo("50.00");
        assertThat(atualizado.limiteDiario()).isEqualByComparingTo("200.00");

        Apostador noBanco = apostadorRepository.findById(existente.getId()).orElseThrow();
        assertThat(noBanco.getSaldo()).isEqualByComparingTo("50.00");
        assertThat(noBanco.getLimiteDiario()).isEqualByComparingTo("200.00");
        assertThat(noBanco.getNome()).isEqualTo("Nome Atualizado");
        assertThat(noBanco.getEmail()).isEqualTo(novoEmail);
    }

    @Test
    void devePermitirAtualizarApostadorMantendoSeuProprioEmail() throws Exception {
        String email = emailUnico("proprio");
        ApostadorResponseDTO criado = criarApostadorViaApi("Paula Mendes", email, LocalDate.of(1993, 3, 10));

        ApostadorRequestDTO payload = new ApostadorRequestDTO(
                "Paula Mendes Editada", email.toUpperCase(), LocalDate.of(1993, 3, 10));

        mockMvc.perform(put("/api/apostadores/{id}", criado.id())
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payload)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nome", is("Paula Mendes Editada")))
                .andExpect(jsonPath("$.email", is(email)));
    }

    @Test
    void deveRetornar409AoAtualizarParaIdadeMenorQue18OuEmailDeOutroApostador() throws Exception {
        String emailA = emailUnico("a");
        String emailB = emailUnico("b");
        criarApostadorViaApi("Apostador A", emailA, LocalDate.of(1990, 5, 5));
        ApostadorResponseDTO apostadorB = criarApostadorViaApi("Apostador B", emailB, LocalDate.of(1992, 6, 6));

        ApostadorRequestDTO menor18 = new ApostadorRequestDTO(
                "Apostador B", emailB, LocalDate.now().minusYears(18).plusDays(1));
        mockMvc.perform(put("/api/apostadores/{id}", apostadorB.id())
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(menor18)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status", is(409)))
                .andExpect(jsonPath("$.mensagem", is("É necessário ter 18 anos ou mais para se cadastrar")))
                .andExpect(jsonPath("$.campos", empty()));

        ApostadorRequestDTO emailOutro = new ApostadorRequestDTO(
                "Apostador B", emailA.toUpperCase(), LocalDate.of(1992, 6, 6));
        mockMvc.perform(put("/api/apostadores/{id}", apostadorB.id())
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(emailOutro)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status", is(409)))
                .andExpect(jsonPath("$.mensagem", is("E-mail já cadastrado")))
                .andExpect(jsonPath("$.campos", empty()));
    }

    @ParameterizedTest
    @ValueSource(longs = {99999L, -1L})
    void deveRetornar404AoAtualizarApostadorInexistente(long id) throws Exception {
        ApostadorRequestDTO payload = new ApostadorRequestDTO(
                "Inexistente", emailUnico("inex"), LocalDate.of(1990, 1, 1));

        mockMvc.perform(put("/api/apostadores/{id}", id)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payload)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status", is(404)))
                .andExpect(jsonPath("$.mensagem", is("Registro não encontrado com o id: " + id)))
                .andExpect(jsonPath("$.campos", empty()));
    }

    @Test
    void deveRetornar400AoAtualizarComIdNaoNumericoOuPayloadInvalido() throws Exception {
        ApostadorRequestDTO valido = new ApostadorRequestDTO(
                "Valido", emailUnico("val"), LocalDate.of(1990, 1, 1));
        mockMvc.perform(put("/api/apostadores/abc")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(valido)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)))
                .andExpect(jsonPath("$.campos", empty()));

        ApostadorResponseDTO criado = criarApostadorViaApi(
                "Para Validar", emailUnico("pv"), LocalDate.of(1990, 1, 1));
        ApostadorRequestDTO invalido = new ApostadorRequestDTO("", "invalido", LocalDate.now().plusDays(1));
        mockMvc.perform(put("/api/apostadores/{id}", criado.id())
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalido)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)))
                .andExpect(jsonPath("$.mensagem", is("Erro de validação nos dados enviados")))
                .andExpect(jsonPath("$.campos[*].campo", containsInAnyOrder("nome", "email", "dataNascimento")));
    }

    @Test
    void deveExcluirFisicamenteApostadorSemDependencias() throws Exception {
        ApostadorResponseDTO criado = criarApostadorViaApi(
                "Para Excluir", emailUnico("del"), LocalDate.of(1988, 12, 1));

        mockMvc.perform(delete("/api/apostadores/{id}", criado.id()).with(csrf()))
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));

        mockMvc.perform(get("/api/apostadores/{id}", criado.id()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status", is(404)))
                .andExpect(jsonPath("$.mensagem", is("Registro não encontrado com o id: " + criado.id())));

        assertThat(apostadorRepository.findById(criado.id())).isEmpty();
    }

    @Test
    void deveExcluirApostadorComAppUserVinculadoERetornar204RemovendoAppUser() throws Exception {
        String email = emailUnico("comuser");
        Apostador apostador = apostadorRepository.save(new Apostador(
                "Apostador Com AppUser",
                email,
                LocalDate.of(1991, 4, 15),
                BigDecimal.ZERO.setScale(2)));
        idsCriados.add(apostador.getId());

        AppUser usuario = appUserRepository.save(new AppUser(
                email,
                passwordEncoder.encode("aposta123"),
                Role.USER,
                apostador));
        assertThat(usuario.getId()).isNotNull();

        mockMvc.perform(delete("/api/apostadores/{id}", apostador.getId()).with(csrf()))
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));

        assertThat(appUserRepository.findByApostadorId(apostador.getId())).isEmpty();
        assertThat(apostadorRepository.findById(apostador.getId())).isEmpty();

        mockMvc.perform(get("/api/apostadores/{id}", apostador.getId()))
                .andExpect(status().isNotFound());
    }

    @ParameterizedTest
    @ValueSource(longs = {99999L, -1L})
    void deveRetornar404AoExcluirApostadorInexistente(long id) throws Exception {
        mockMvc.perform(delete("/api/apostadores/{id}", id).with(csrf()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status", is(404)))
                .andExpect(jsonPath("$.mensagem", is("Registro não encontrado com o id: " + id)))
                .andExpect(jsonPath("$.campos", empty()));
    }

    @Test
    void deveRetornar400AoExcluirApostadorComIdNaoNumerico() throws Exception {
        mockMvc.perform(delete("/api/apostadores/abc").with(csrf()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)))
                .andExpect(jsonPath("$.mensagem", not(empty())))
                .andExpect(jsonPath("$.campos", empty()));
    }

    @Test
    void deveRetornar409AoExcluirApostadorComDependenciasVinculadasEManterRegistro() throws Exception {
        ApostadorResponseDTO criado = criarApostadorViaApi(
                "Com Dependencias", emailUnico("dep"), LocalDate.of(1989, 11, 2));

        when(verificadorDependenciasApostador.possuiDependencias(criado.id())).thenReturn(true);

        mockMvc.perform(delete("/api/apostadores/{id}", criado.id()).with(csrf()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status", is(409)))
                .andExpect(jsonPath("$.mensagem",
                        is("Não é possível excluir um apostador que possui apostas ou transações vinculadas")))
                .andExpect(jsonPath("$.campos", empty()));

        assertThat(apostadorRepository.findById(criado.id())).isPresent();
    }

    private ApostadorResponseDTO criarApostadorViaApi(
            String nome,
            String email,
            LocalDate dataNascimento) throws Exception {
        ApostadorRequestDTO payload = new ApostadorRequestDTO(nome, email, dataNascimento);
        MvcResult result = mockMvc.perform(post("/api/apostadores")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payload)))
                .andExpect(status().isCreated())
                .andReturn();
        ApostadorResponseDTO criado = lerResposta(result);
        idsCriados.add(criado.id());
        return criado;
    }

    private ApostadorResponseDTO lerResposta(MvcResult result) throws Exception {
        return objectMapper.readValue(result.getResponse().getContentAsString(), ApostadorResponseDTO.class);
    }

    private String emailUnico(String prefixo) {
        return prefixo + "." + UUID.randomUUID().toString().substring(0, 8) + "@cassino.com";
    }
}
