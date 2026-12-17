package com.uneb.lp3.cassino.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.notNullValue;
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

import com.uneb.lp3.cassino.dto.OpcaoApostaRequestDTO;
import com.uneb.lp3.cassino.dto.OpcaoApostaResponseDTO;
import com.uneb.lp3.cassino.enums.StatusEvento;
import com.uneb.lp3.cassino.model.Evento;
import com.uneb.lp3.cassino.model.OpcaoAposta;
import com.uneb.lp3.cassino.repository.EventoRepository;
import com.uneb.lp3.cassino.repository.OpcaoApostaRepository;
import com.uneb.lp3.cassino.service.VerificadorApostasOpcao;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest
@AutoConfigureMockMvc
@WithMockUser(username = "admin", roles = {"ADMIN"})
class OpcaoApostaControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private EventoRepository eventoRepository;

    @Autowired
    private OpcaoApostaRepository opcaoApostaRepository;

    @MockitoBean
    private VerificadorApostasOpcao verificadorApostasOpcao;

    private final List<Long> opcaoIdsCriadas = new ArrayList<>();
    private final List<Long> eventoIdsCriados = new ArrayList<>();

    @BeforeEach
    void configurarMocks() {
        reset(verificadorApostasOpcao);
        when(verificadorApostasOpcao.possuiApostasVinculadas(anyLong())).thenReturn(false);
    }

    @AfterEach
    void limparFixtures() {
        if (!opcaoIdsCriadas.isEmpty()) {
            opcaoApostaRepository.deleteAll(opcaoApostaRepository.findAllById(opcaoIdsCriadas));
            opcaoIdsCriadas.clear();
        }
        if (!eventoIdsCriados.isEmpty()) {
            eventoRepository.deleteAll(eventoRepository.findAllById(eventoIdsCriados));
            eventoIdsCriados.clear();
        }
    }

    @Test
    void deveListarOpcoesDoEventoOrdenadasPorId() throws Exception {
        Evento evento = criarEventoNoBanco(StatusEvento.ABERTO);
        OpcaoApostaResponseDTO op1 = criarOpcaoViaApi(evento.getId(), "Vitória Casa", new BigDecimal("2.10"));
        OpcaoApostaResponseDTO op2 = criarOpcaoViaApi(evento.getId(), "Empate", new BigDecimal("3.25"));
        OpcaoApostaResponseDTO op3 = criarOpcaoViaApi(evento.getId(), "Vitória Visitante", new BigDecimal("3.40"));

        MvcResult result = mockMvc.perform(get("/api/eventos/{eventoId}/opcoes", evento.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3)))
                .andExpect(jsonPath("$[*].id", contains(
                        op1.id().intValue(), op2.id().intValue(), op3.id().intValue())))
                .andExpect(jsonPath("$[0].eventoId", is(evento.getId().intValue())))
                .andExpect(jsonPath("$[0].descricao", is("Vitória Casa")))
                .andExpect(jsonPath("$[1].descricao", is("Empate")))
                .andExpect(jsonPath("$[2].descricao", is("Vitória Visitante")))
                .andReturn();

        List<OpcaoApostaResponseDTO> lista = objectMapper.readValue(
                result.getResponse().getContentAsString(),
                new TypeReference<List<OpcaoApostaResponseDTO>>() {});
        assertThat(lista).extracting(OpcaoApostaResponseDTO::id)
                .containsExactly(op1.id(), op2.id(), op3.id());
        assertThat(lista.get(0).odd()).isEqualByComparingTo("2.10");
        assertThat(lista.get(0).odd().scale()).isEqualTo(2);
    }

    @Test
    void deveRetornarListaVaziaQuandoEventoNaoPossuirOpcoes() throws Exception {
        Evento evento = criarEventoNoBanco(StatusEvento.ABERTO);

        mockMvc.perform(get("/api/eventos/{eventoId}/opcoes", evento.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", empty()));
    }

    @ParameterizedTest
    @ValueSource(longs = {99999L, -1L})
    void deveRetornar404AoListarOpcoesDeEventoInexistente(long eventoId) throws Exception {
        mockMvc.perform(get("/api/eventos/{eventoId}/opcoes", eventoId))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status", is(404)))
                .andExpect(jsonPath("$.mensagem", is("Registro não encontrado com o id: " + eventoId)))
                .andExpect(jsonPath("$.campos", empty()));
    }

    @Test
    void deveRetornar400AoListarOpcoesComEventoIdNaoNumerico() throws Exception {
        mockMvc.perform(get("/api/eventos/abc/opcoes"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)))
                .andExpect(jsonPath("$.mensagem", not(empty())))
                .andExpect(jsonPath("$.campos", empty()));
    }

    @Test
    void deveCriarOpcaoParaEventoAbertoNormalizandoOddECamposDesconhecidosIgnorados() throws Exception {
        Evento evento = criarEventoNoBanco(StatusEvento.ABERTO);
        String jsonComExtras = """
                {
                  "id": 999999,
                  "descricao": "  Vitória Bahia  ",
                  "odd": 2.1,
                  "campoDesconhecido": "ignorar"
                }
                """;

        MvcResult result = mockMvc.perform(post("/api/eventos/{eventoId}/opcoes", evento.getId())
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonComExtras))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id", notNullValue()))
                .andExpect(jsonPath("$.id", not(999999)))
                .andExpect(jsonPath("$.eventoId", is(evento.getId().intValue())))
                .andExpect(jsonPath("$.descricao", is("Vitória Bahia")))
                .andReturn();

        String body = result.getResponse().getContentAsString();
        OpcaoApostaResponseDTO criada = objectMapper.readValue(body, OpcaoApostaResponseDTO.class);
        opcaoIdsCriadas.add(criada.id());

        assertThat(criada.odd()).isEqualByComparingTo("2.10");
        assertThat(criada.odd().scale()).isEqualTo(2);
        assertThat(body).contains("\"odd\":2.10");
    }

    @ParameterizedTest
    @MethodSource("oddsInvalidasJson")
    void deveRetornar400AoCriarOpcaoComOddInvalida(String oddJson) throws Exception {
        Evento evento = criarEventoNoBanco(StatusEvento.ABERTO);
        String payload = """
                {
                  "descricao": "Empate",
                  "odd": %s
                }
                """.formatted(oddJson);

        mockMvc.perform(post("/api/eventos/{eventoId}/opcoes", evento.getId())
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)))
                .andExpect(jsonPath("$.mensagem", is("Erro de validação nos dados enviados")))
                .andExpect(jsonPath("$.campos[*].campo", hasItem("odd")));
    }

    @Test
    void deveRetornar400AoCriarOpcaoComDescricaoEmBrancoOuJsonMalformado() throws Exception {
        Evento evento = criarEventoNoBanco(StatusEvento.ABERTO);
        OpcaoApostaRequestDTO invalido = new OpcaoApostaRequestDTO("   ", new BigDecimal("2.00"));

        mockMvc.perform(post("/api/eventos/{eventoId}/opcoes", evento.getId())
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalido)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)))
                .andExpect(jsonPath("$.mensagem", is("Erro de validação nos dados enviados")))
                .andExpect(jsonPath("$.campos[*].campo", hasItem("descricao")));

        mockMvc.perform(post("/api/eventos/{eventoId}/opcoes", evento.getId())
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{ \"descricao\": \"Empate\", "))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)))
                .andExpect(jsonPath("$.mensagem", is("Corpo da requisição inválido ou malformado")))
                .andExpect(jsonPath("$.campos", empty()));
    }

    @ParameterizedTest
    @ValueSource(longs = {99999L, -1L})
    void deveRetornar404AoCriarOpcaoParaEventoInexistente(long eventoId) throws Exception {
        OpcaoApostaRequestDTO payload = new OpcaoApostaRequestDTO("Empate", new BigDecimal("3.00"));

        mockMvc.perform(post("/api/eventos/{eventoId}/opcoes", eventoId)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payload)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status", is(404)))
                .andExpect(jsonPath("$.mensagem", is("Registro não encontrado com o id: " + eventoId)))
                .andExpect(jsonPath("$.campos", empty()));
    }

    @ParameterizedTest
    @EnumSource(value = StatusEvento.class, names = {"ENCERRADO", "CANCELADO"})
    void deveRetornar409AoCriarOpcaoParaEventoNaoAberto(StatusEvento statusBloqueado) throws Exception {
        Evento evento = criarEventoNoBanco(statusBloqueado);
        OpcaoApostaRequestDTO payload = new OpcaoApostaRequestDTO("Empate", new BigDecimal("3.00"));

        mockMvc.perform(post("/api/eventos/{eventoId}/opcoes", evento.getId())
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payload)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status", is(409)))
                .andExpect(jsonPath("$.mensagem", is("Apenas eventos com status ABERTO podem receber opções de aposta")))
                .andExpect(jsonPath("$.campos", empty()));
    }

    @Test
    void deveRetornar409AoCriarOpcaoComDescricaoDuplicadaNoMesmoEvento() throws Exception {
        Evento evento = criarEventoNoBanco(StatusEvento.ABERTO);
        criarOpcaoViaApi(evento.getId(), "Vitória Bahia", new BigDecimal("2.10"));

        OpcaoApostaRequestDTO duplicada = new OpcaoApostaRequestDTO("  vitória bahia  ", new BigDecimal("2.50"));

        mockMvc.perform(post("/api/eventos/{eventoId}/opcoes", evento.getId())
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(duplicada)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status", is(409)))
                .andExpect(jsonPath("$.mensagem",
                        is("Já existe uma opção de aposta com esta descrição para este evento")))
                .andExpect(jsonPath("$.campos", empty()));
    }

    @Test
    void deveAtualizarOpcaoDeEventoAbertoPermitindoPropriaDescricaoENovaDescricao() throws Exception {
        Evento evento = criarEventoNoBanco(StatusEvento.ABERTO);
        OpcaoApostaResponseDTO criada = criarOpcaoViaApi(evento.getId(), "Empate", new BigDecimal("3.20"));

        OpcaoApostaRequestDTO mesmaDescricao = new OpcaoApostaRequestDTO("  empate  ", new BigDecimal("3.5"));
        mockMvc.perform(put("/api/opcoes/{id}", criada.id())
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(mesmaDescricao)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id", is(criada.id().intValue())))
                .andExpect(jsonPath("$.descricao", is("empate")));

        OpcaoApostaRequestDTO novaDescricao = new OpcaoApostaRequestDTO("  Empate com Gols  ", new BigDecimal("4.1"));
        MvcResult result = mockMvc.perform(put("/api/opcoes/{id}", criada.id())
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(novaDescricao)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id", is(criada.id().intValue())))
                .andExpect(jsonPath("$.eventoId", is(evento.getId().intValue())))
                .andExpect(jsonPath("$.descricao", is("Empate com Gols")))
                .andReturn();

        OpcaoApostaResponseDTO atualizada = objectMapper.readValue(
                result.getResponse().getContentAsString(), OpcaoApostaResponseDTO.class);
        assertThat(atualizada.odd()).isEqualByComparingTo("4.10");
        assertThat(atualizada.odd().scale()).isEqualTo(2);
    }

    @ParameterizedTest
    @ValueSource(strings = {"1.00", "0.50"})
    void deveRetornar400AoAtualizarOpcaoComOddInvalida(String oddInvalida) throws Exception {
        Evento evento = criarEventoNoBanco(StatusEvento.ABERTO);
        OpcaoApostaResponseDTO criada = criarOpcaoViaApi(evento.getId(), "Empate", new BigDecimal("3.20"));

        OpcaoApostaRequestDTO payload = new OpcaoApostaRequestDTO("Empate", new BigDecimal(oddInvalida));

        mockMvc.perform(put("/api/opcoes/{id}", criada.id())
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payload)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)))
                .andExpect(jsonPath("$.mensagem", is("Erro de validação nos dados enviados")))
                .andExpect(jsonPath("$.campos[*].campo", hasItem("odd")));
    }

    @Test
    void deveRetornar400AoAtualizarOpcaoComDescricaoEmBrancoOuIdNaoNumerico() throws Exception {
        Evento evento = criarEventoNoBanco(StatusEvento.ABERTO);
        OpcaoApostaResponseDTO criada = criarOpcaoViaApi(evento.getId(), "Empate", new BigDecimal("3.20"));

        OpcaoApostaRequestDTO payloadInvalido = new OpcaoApostaRequestDTO("   ", new BigDecimal("2.50"));
        mockMvc.perform(put("/api/opcoes/{id}", criada.id())
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payloadInvalido)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)))
                .andExpect(jsonPath("$.campos[*].campo", hasItem("descricao")));

        OpcaoApostaRequestDTO payloadValido = new OpcaoApostaRequestDTO("Empate", new BigDecimal("2.50"));
        mockMvc.perform(put("/api/opcoes/abc")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payloadValido)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)))
                .andExpect(jsonPath("$.campos", empty()));
    }

    @ParameterizedTest
    @ValueSource(longs = {99999L, -1L})
    void deveRetornar404AoAtualizarOpcaoInexistente(long id) throws Exception {
        OpcaoApostaRequestDTO payload = new OpcaoApostaRequestDTO("Empate", new BigDecimal("2.50"));

        mockMvc.perform(put("/api/opcoes/{id}", id)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payload)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status", is(404)))
                .andExpect(jsonPath("$.mensagem", is("Registro não encontrado com o id: " + id)))
                .andExpect(jsonPath("$.campos", empty()));
    }

    @ParameterizedTest
    @EnumSource(value = StatusEvento.class, names = {"ENCERRADO", "CANCELADO"})
    void deveRetornar409AoAtualizarOpcaoDeEventoNaoAberto(StatusEvento statusBloqueado) throws Exception {
        Evento evento = criarEventoNoBanco(statusBloqueado);
        OpcaoAposta opcao = criarOpcaoNoBanco(evento, "Empate", new BigDecimal("3.10"));
        OpcaoApostaRequestDTO payload = new OpcaoApostaRequestDTO("Empate Editado", new BigDecimal("3.50"));

        mockMvc.perform(put("/api/opcoes/{id}", opcao.getId())
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payload)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status", is(409)))
                .andExpect(jsonPath("$.mensagem", is("Apenas opções de eventos com status ABERTO podem ser alteradas")))
                .andExpect(jsonPath("$.campos", empty()));
    }

    @Test
    void deveRetornar409AoAtualizarOpcaoParaDescricaoDuplicadaNoMesmoEvento() throws Exception {
        Evento evento = criarEventoNoBanco(StatusEvento.ABERTO);
        criarOpcaoViaApi(evento.getId(), "Vitória Bahia", new BigDecimal("2.10"));
        OpcaoApostaResponseDTO empate = criarOpcaoViaApi(evento.getId(), "Empate", new BigDecimal("3.20"));

        OpcaoApostaRequestDTO payloadDuplicado = new OpcaoApostaRequestDTO("  VITÓRIA BAHIA ", new BigDecimal("2.40"));

        mockMvc.perform(put("/api/opcoes/{id}", empate.id())
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payloadDuplicado)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status", is(409)))
                .andExpect(jsonPath("$.mensagem",
                        is("Já existe uma opção de aposta com esta descrição para este evento")))
                .andExpect(jsonPath("$.campos", empty()));
    }

    @Test
    void deveExcluirOpcaoDeEventoAbertoEConfirmarRemocaoViaGet() throws Exception {
        Evento evento = criarEventoNoBanco(StatusEvento.ABERTO);
        OpcaoApostaResponseDTO criada = criarOpcaoViaApi(evento.getId(), "Vitória Casa", new BigDecimal("2.20"));

        mockMvc.perform(delete("/api/opcoes/{id}", criada.id()).with(csrf()))
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));

        mockMvc.perform(get("/api/eventos/{eventoId}/opcoes", evento.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", empty()));

        assertThat(opcaoApostaRepository.findById(criada.id())).isEmpty();
        assertThat(eventoRepository.findById(evento.getId())).isPresent();
    }

    @ParameterizedTest
    @ValueSource(longs = {99999L, -1L})
    void deveRetornar404AoExcluirOpcaoInexistente(long id) throws Exception {
        mockMvc.perform(delete("/api/opcoes/{id}", id).with(csrf()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status", is(404)))
                .andExpect(jsonPath("$.mensagem", is("Registro não encontrado com o id: " + id)))
                .andExpect(jsonPath("$.campos", empty()));
    }

    @Test
    void deveRetornar400AoExcluirOpcaoComIdNaoNumerico() throws Exception {
        mockMvc.perform(delete("/api/opcoes/abc").with(csrf()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)))
                .andExpect(jsonPath("$.mensagem", not(empty())))
                .andExpect(jsonPath("$.campos", empty()));
    }

    @ParameterizedTest
    @EnumSource(value = StatusEvento.class, names = {"ENCERRADO", "CANCELADO"})
    void deveRetornar409AoExcluirOpcaoDeEventoNaoAberto(StatusEvento statusBloqueado) throws Exception {
        Evento evento = criarEventoNoBanco(statusBloqueado);
        OpcaoAposta opcao = criarOpcaoNoBanco(evento, "Empate", new BigDecimal("3.10"));

        mockMvc.perform(delete("/api/opcoes/{id}", opcao.getId()).with(csrf()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status", is(409)))
                .andExpect(jsonPath("$.mensagem", is("Apenas opções de eventos com status ABERTO podem ser removidas")))
                .andExpect(jsonPath("$.campos", empty()));

        assertThat(opcaoApostaRepository.findById(opcao.getId())).isPresent();
    }

    @Test
    void deveRetornar409AoExcluirOpcaoComApostasVinculadasEManterRegistro() throws Exception {
        Evento evento = criarEventoNoBanco(StatusEvento.ABERTO);
        OpcaoApostaResponseDTO criada = criarOpcaoViaApi(evento.getId(), "Vitória Casa", new BigDecimal("2.10"));

        when(verificadorApostasOpcao.possuiApostasVinculadas(criada.id())).thenReturn(true);

        mockMvc.perform(delete("/api/opcoes/{id}", criada.id()).with(csrf()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status", is(409)))
                .andExpect(jsonPath("$.mensagem",
                        is("Não é possível remover uma opção de aposta com apostas vinculadas")))
                .andExpect(jsonPath("$.campos", empty()));

        assertThat(opcaoApostaRepository.findById(criada.id())).isPresent();
    }

    private static Stream<String> oddsInvalidasJson() {
        return Stream.of("1.00", "0.50", "-1.00", "1.001", "10000.00", "null");
    }

    private Evento criarEventoNoBanco(StatusEvento status) {
        Evento salvo = eventoRepository.save(new Evento(
                "Time A x Time B",
                "Futebol",
                LocalDateTime.of(2026, 12, 28, 20, 0),
                status));
        eventoIdsCriados.add(salvo.getId());
        return salvo;
    }

    private OpcaoAposta criarOpcaoNoBanco(Evento evento, String descricao, BigDecimal odd) {
        OpcaoAposta salva = opcaoApostaRepository.save(new OpcaoAposta(evento, descricao, odd));
        opcaoIdsCriadas.add(salva.getId());
        return salva;
    }

    private OpcaoApostaResponseDTO criarOpcaoViaApi(Long eventoId, String descricao, BigDecimal odd) throws Exception {
        OpcaoApostaRequestDTO payload = new OpcaoApostaRequestDTO(descricao, odd);
        MvcResult result = mockMvc.perform(post("/api/eventos/{eventoId}/opcoes", eventoId)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payload)))
                .andExpect(status().isCreated())
                .andReturn();
        OpcaoApostaResponseDTO criada = objectMapper.readValue(
                result.getResponse().getContentAsString(), OpcaoApostaResponseDTO.class);
        opcaoIdsCriadas.add(criada.id());
        return criada;
    }
}
