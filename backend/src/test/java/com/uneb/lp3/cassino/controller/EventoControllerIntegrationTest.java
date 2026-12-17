package com.uneb.lp3.cassino.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.lessThanOrEqualTo;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.uneb.lp3.cassino.dto.EventoRequestDTO;
import com.uneb.lp3.cassino.dto.EventoResponseDTO;
import com.uneb.lp3.cassino.enums.StatusEvento;
import com.uneb.lp3.cassino.model.Evento;
import com.uneb.lp3.cassino.repository.EventoRepository;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest
@AutoConfigureMockMvc
@WithMockUser(username = "admin", roles = {"ADMIN"})
class EventoControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private EventoRepository eventoRepository;

    private final List<Long> idsCriados = new ArrayList<>();

    @AfterEach
    void limparFixtures() {
        if (!idsCriados.isEmpty()) {
            List<Evento> paraRemover = eventoRepository.findAllById(idsCriados);
            eventoRepository.deleteAll(paraRemover);
            idsCriados.clear();
        }
    }

    @Test
    void deveCriarEventoValidoComStatusAberto() throws Exception {
        LocalDateTime inicio = LocalDateTime.of(2026, 12, 25, 20, 0);
        EventoRequestDTO payload = new EventoRequestDTO("Brasil x França", "Futebol", inicio);

        MvcResult result = mockMvc.perform(post("/api/eventos")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payload)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id", notNullValue()))
                .andExpect(jsonPath("$.participantes", is("Brasil x França")))
                .andExpect(jsonPath("$.modalidade", is("Futebol")))
                .andExpect(jsonPath("$.dataHoraInicio", is("2026-12-25T20:00:00")))
                .andExpect(jsonPath("$.status", is("ABERTO")))
                .andReturn();

        EventoResponseDTO criado = lerResposta(result);
        idsCriados.add(criado.id());
    }

    @ParameterizedTest
    @ValueSource(strings = {"ENCERRADO", "CANCELADO"})
    void deveIgnorarStatusEIdEnviadosNaCriacaoEForcarStatusAberto(String statusEnviado) throws Exception {
        String jsonComCamposProtegidos = """
                {
                  "id": 999999,
                  "participantes": "Time Alfa x Time Beta",
                  "modalidade": "Basquete",
                  "dataHoraInicio": "2026-12-26T18:30:00",
                  "status": "%s"
                }
                """.formatted(statusEnviado);

        MvcResult result = mockMvc.perform(post("/api/eventos")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonComCamposProtegidos))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id", notNullValue()))
                .andExpect(jsonPath("$.id", not(999999)))
                .andExpect(jsonPath("$.status", is("ABERTO")))
                .andReturn();

        EventoResponseDTO criado = lerResposta(result);
        idsCriados.add(criado.id());
        assertThat(criado.status()).isEqualTo(StatusEvento.ABERTO);
    }

    @Test
    void deveListarEventosPaginadosComPageDTO() throws Exception {
        criarEventoViaApi("Fixture Pagina 1", "Futsal", LocalDateTime.of(2026, 12, 20, 14, 0));
        criarEventoViaApi("Fixture Pagina 2", "Futsal", LocalDateTime.of(2026, 12, 21, 14, 0));
        criarEventoViaApi("Fixture Pagina 3", "Futsal", LocalDateTime.of(2026, 12, 22, 14, 0));

        mockMvc.perform(get("/api/eventos")
                        .param("page", "0")
                        .param("size", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(lessThanOrEqualTo(2))))
                .andExpect(jsonPath("$.content", hasSize(2)))
                .andExpect(jsonPath("$.totalElements", greaterThanOrEqualTo(3)))
                .andExpect(jsonPath("$.totalPages", greaterThanOrEqualTo(2)));
    }

    @Test
    void deveFiltrarPorStatusModalidadeComTrimECombinacao() throws Exception {
        String token = "IsoMod_" + UUID.randomUUID().toString().substring(0, 8);
        String modalidadeUnica = "Futebol " + token;
        LocalDateTime inicio = LocalDateTime.of(2026, 12, 28, 16, 0);

        EventoResponseDTO aberto = criarEventoViaApi("Clube A x Clube B", modalidadeUnica, inicio);
        Evento encerrado = salvarDiretoNoBanco("Clube C x Clube D", modalidadeUnica, inicio, StatusEvento.ENCERRADO);

        mockMvc.perform(get("/api/eventos").param("status", "ABERTO"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].status", everyItem(is("ABERTO"))))
                .andExpect(jsonPath("$.content[*].id", hasItem(aberto.id().intValue())));

        mockMvc.perform(get("/api/eventos").param("modalidade", "  " + token.toLowerCase() + "  "))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements", is(2)))
                .andExpect(jsonPath("$.content[*].id",
                        containsInAnyOrder(aberto.id().intValue(), encerrado.getId().intValue())));

        mockMvc.perform(get("/api/eventos")
                        .param("status", "ABERTO")
                        .param("modalidade", "  futebol " + token.toLowerCase() + "  "))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements", is(1)))
                .andExpect(jsonPath("$.content[0].id", is(aberto.id().intValue())))
                .andExpect(jsonPath("$.content[0].status", is("ABERTO")));
    }

    @Test
    void deveBuscarEventoPorIdExistente() throws Exception {
        EventoResponseDTO criado = criarEventoViaApi(
                "Equipe Norte x Equipe Sul",
                "Handebol",
                LocalDateTime.of(2026, 12, 29, 15, 0));

        mockMvc.perform(get("/api/eventos/{id}", criado.id()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id", is(criado.id().intValue())))
                .andExpect(jsonPath("$.participantes", is("Equipe Norte x Equipe Sul")))
                .andExpect(jsonPath("$.modalidade", is("Handebol")))
                .andExpect(jsonPath("$.dataHoraInicio", is("2026-12-29T15:00:00")))
                .andExpect(jsonPath("$.status", is("ABERTO")));
    }

    @Test
    void deveAtualizarEventoAbertoMantendoIdEStatus() throws Exception {
        EventoResponseDTO criado = criarEventoViaApi(
                "Antes A x Antes B",
                "Tênis",
                LocalDateTime.of(2026, 12, 22, 10, 0));

        String payloadEdicao = """
                {
                  "id": 77777,
                  "participantes": "Depois A x Depois B",
                  "modalidade": "Vôlei",
                  "dataHoraInicio": "2026-12-30T19:45:00",
                  "status": "ENCERRADO"
                }
                """;

        mockMvc.perform(put("/api/eventos/{id}", criado.id())
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payloadEdicao))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id", is(criado.id().intValue())))
                .andExpect(jsonPath("$.participantes", is("Depois A x Depois B")))
                .andExpect(jsonPath("$.modalidade", is("Vôlei")))
                .andExpect(jsonPath("$.dataHoraInicio", is("2026-12-30T19:45:00")))
                .andExpect(jsonPath("$.status", is("ABERTO")));

        mockMvc.perform(get("/api/eventos/{id}", criado.id()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.participantes", is("Depois A x Depois B")))
                .andExpect(jsonPath("$.status", is("ABERTO")));
    }

    @Test
    void deveExcluirEventoAbertoERetornar404EmConsultaPosterior() throws Exception {
        EventoResponseDTO criado = criarEventoViaApi(
                "Para Excluir A x B",
                "Boxe",
                LocalDateTime.of(2026, 12, 27, 21, 0));

        mockMvc.perform(delete("/api/eventos/{id}", criado.id()).with(csrf()))
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));

        mockMvc.perform(get("/api/eventos/{id}", criado.id()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status", is(404)))
                .andExpect(jsonPath("$.mensagem", is("Registro não encontrado com o id: " + criado.id())))
                .andExpect(jsonPath("$.campos", empty()));
    }

    @ParameterizedTest
    @ValueSource(strings = {"GET", "PUT", "DELETE"})
    void deveRetornar400QuandoIdForNaoNumerico(String metodo) throws Exception {
        mockMvc.perform(criarRequisicaoPorMetodo(metodo, "/api/eventos/abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)))
                .andExpect(jsonPath("$.mensagem", not(empty())))
                .andExpect(jsonPath("$.campos", empty()));
    }

    @ParameterizedTest
    @CsvSource({
        "GET, -1",
        "PUT, -1",
        "DELETE, -1",
        "GET, 99999",
        "PUT, 99999",
        "DELETE, 99999"
    })
    void deveRetornar404QuandoIdForNegativoOuInexistente(String metodo, long id) throws Exception {
        mockMvc.perform(criarRequisicaoPorMetodo(metodo, "/api/eventos/" + id))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status", is(404)))
                .andExpect(jsonPath("$.mensagem", is("Registro não encontrado com o id: " + id)))
                .andExpect(jsonPath("$.campos", empty()));
    }

    @ParameterizedTest
    @CsvSource({
        "page, -1",
        "size, 0",
        "size, 101"
    })
    void deveRetornar400ComNomeFolhaDoParametroQuandoPaginacaoForInvalida(String param, String valor) throws Exception {
        mockMvc.perform(get("/api/eventos").param(param, valor))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)))
                .andExpect(jsonPath("$.mensagem", is("Erro de validação nos parâmetros da requisição")))
                .andExpect(jsonPath("$.campos", hasSize(1)))
                .andExpect(jsonPath("$.campos[0].campo", is(param)))
                .andExpect(jsonPath("$.campos[0].mensagem", not(empty())));
    }

    @Test
    void deveRetornar400QuandoStatusDaQueryForInvalido() throws Exception {
        mockMvc.perform(get("/api/eventos").param("status", "INEXISTENTE"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)))
                .andExpect(jsonPath("$.mensagem", not(empty())))
                .andExpect(jsonPath("$.campos", empty()));
    }

    @Test
    void deveRetornar400ComCamposInvalidosAoCriarComPayloadInvalido() throws Exception {
        EventoRequestDTO invalido = new EventoRequestDTO("", "   ", null);

        mockMvc.perform(post("/api/eventos")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalido)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)))
                .andExpect(jsonPath("$.mensagem", is("Erro de validação nos dados enviados")))
                .andExpect(jsonPath("$.campos", hasSize(3)))
                .andExpect(jsonPath("$.campos[*].campo",
                        containsInAnyOrder("participantes", "modalidade", "dataHoraInicio")));
    }

    @Test
    void deveRetornar400ComCamposInvalidosAoAtualizarComPayloadInvalido() throws Exception {
        EventoResponseDTO criado = criarEventoViaApi(
                "Valido x Valido",
                "Tênis",
                LocalDateTime.of(2026, 12, 24, 11, 0));
        EventoRequestDTO invalido = new EventoRequestDTO("", "   ", null);

        mockMvc.perform(put("/api/eventos/{id}", criado.id())
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalido)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)))
                .andExpect(jsonPath("$.mensagem", is("Erro de validação nos dados enviados")))
                .andExpect(jsonPath("$.campos", hasSize(3)))
                .andExpect(jsonPath("$.campos[*].campo",
                        containsInAnyOrder("participantes", "modalidade", "dataHoraInicio")));
    }

    @Test
    void deveRetornar400QuandoJsonForMalformado() throws Exception {
        mockMvc.perform(post("/api/eventos")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{ \"participantes\": \"A x B\", "))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)))
                .andExpect(jsonPath("$.mensagem", is("Corpo da requisição inválido ou malformado")))
                .andExpect(jsonPath("$.campos", empty()));
    }

    @ParameterizedTest
    @EnumSource(value = StatusEvento.class, names = {"ENCERRADO", "CANCELADO"})
    void deveRetornar409AoAtualizarOuExcluirEventoNaoAberto(StatusEvento statusBloqueado) throws Exception {
        Evento bloqueado = salvarDiretoNoBanco(
                "Evento Bloqueado A x B",
                "MMA",
                LocalDateTime.of(2026, 12, 19, 22, 0),
                statusBloqueado);

        EventoRequestDTO payload = new EventoRequestDTO(
                "Tentativa Edição",
                "MMA",
                LocalDateTime.of(2026, 12, 30, 22, 0));

        mockMvc.perform(put("/api/eventos/{id}", bloqueado.getId())
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payload)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status", is(409)))
                .andExpect(jsonPath("$.mensagem", is("Apenas eventos com status ABERTO podem ser editados")))
                .andExpect(jsonPath("$.campos", empty()));

        mockMvc.perform(delete("/api/eventos/{id}", bloqueado.getId()).with(csrf()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status", is(409)))
                .andExpect(jsonPath("$.mensagem", is("Apenas eventos com status ABERTO podem ser excluídos")))
                .andExpect(jsonPath("$.campos", empty()));

        assertThat(eventoRepository.findById(bloqueado.getId())).isPresent();
    }

    @Test
    void devePreservarStatus405E404DoSpringMvcComoErroResposta() throws Exception {
        mockMvc.perform(post("/api/eventos/1")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.status", is(405)))
                .andExpect(jsonPath("$.mensagem", is("Método HTTP não suportado para este recurso")))
                .andExpect(jsonPath("$.campos", empty()));

        mockMvc.perform(get("/api/rota-inexistente"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status", is(404)))
                .andExpect(jsonPath("$.mensagem", is("Recurso não encontrado")))
                .andExpect(jsonPath("$.campos", empty()));
    }

    private MockHttpServletRequestBuilder criarRequisicaoPorMetodo(String metodo, String url) throws Exception {
        return switch (metodo) {
            case "GET" -> get(url);
            case "PUT" -> put(url)
                    .with(csrf())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(new EventoRequestDTO(
                            "Time A x Time B",
                            "Futebol",
                            LocalDateTime.of(2026, 12, 25, 18, 0))));
            case "DELETE" -> delete(url).with(csrf());
            default -> throw new IllegalArgumentException("Método não suportado no teste: " + metodo);
        };
    }

    private EventoResponseDTO criarEventoViaApi(
            String participantes,
            String modalidade,
            LocalDateTime dataHoraInicio) throws Exception {
        EventoRequestDTO request = new EventoRequestDTO(participantes, modalidade, dataHoraInicio);
        MvcResult result = mockMvc.perform(post("/api/eventos")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andReturn();
        EventoResponseDTO criado = lerResposta(result);
        idsCriados.add(criado.id());
        return criado;
    }

    private Evento salvarDiretoNoBanco(
            String participantes,
            String modalidade,
            LocalDateTime dataHoraInicio,
            StatusEvento status) {
        Evento salvo = eventoRepository.save(new Evento(participantes, modalidade, dataHoraInicio, status));
        idsCriados.add(salvo.getId());
        return salvo;
    }

    private EventoResponseDTO lerResposta(MvcResult result) throws Exception {
        return objectMapper.readValue(result.getResponse().getContentAsString(), EventoResponseDTO.class);
    }
}
