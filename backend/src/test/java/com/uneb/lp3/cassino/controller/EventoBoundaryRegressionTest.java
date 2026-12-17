package com.uneb.lp3.cassino.controller;

import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.greaterThan;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.uneb.lp3.cassino.dto.EventoRequestDTO;
import com.uneb.lp3.cassino.dto.EventoResponseDTO;
import com.uneb.lp3.cassino.model.Evento;
import com.uneb.lp3.cassino.repository.EventoRepository;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest
@AutoConfigureMockMvc
@WithMockUser(username = "admin", roles = {"ADMIN"})
class EventoBoundaryRegressionTest {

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
    void deveAceitarComprimentosMaximosExatosDeParticipantesEModalidade() throws Exception {
        String participantes200 = "P".repeat(200);
        String modalidade50 = "M".repeat(50);
        EventoRequestDTO payload = new EventoRequestDTO(
                participantes200,
                modalidade50,
                LocalDateTime.of(2027, 2, 10, 18, 0));

        MvcResult result = mockMvc.perform(post("/api/eventos")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payload)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.participantes", is(participantes200)))
                .andExpect(jsonPath("$.modalidade", is(modalidade50)))
                .andExpect(jsonPath("$.status", is("ABERTO")))
                .andReturn();

        EventoResponseDTO criado = objectMapper.readValue(
                result.getResponse().getContentAsString(),
                EventoResponseDTO.class);
        idsCriados.add(criado.id());
    }

    @Test
    void deveRejeitarComprimentosAcimaDoMaximoParaParticipantesEModalidade() throws Exception {
        EventoRequestDTO payload = new EventoRequestDTO(
                "P".repeat(201),
                "M".repeat(51),
                LocalDateTime.of(2027, 2, 10, 18, 0));

        mockMvc.perform(post("/api/eventos")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payload)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)))
                .andExpect(jsonPath("$.mensagem", is("Erro de validação nos dados enviados")))
                .andExpect(jsonPath("$.campos", hasSize(2)));
    }

    @Test
    void deveRetornar404ParaIdZeroEmGetPutEDelete() throws Exception {
        EventoRequestDTO payload = new EventoRequestDTO(
                "Time A x Time B",
                "Futebol",
                LocalDateTime.of(2027, 3, 1, 16, 0));

        mockMvc.perform(get("/api/eventos/0"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status", is(404)))
                .andExpect(jsonPath("$.mensagem", is("Registro não encontrado com o id: 0")))
                .andExpect(jsonPath("$.campos", empty()));

        mockMvc.perform(put("/api/eventos/0")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payload)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status", is(404)))
                .andExpect(jsonPath("$.mensagem", is("Registro não encontrado com o id: 0")));

        mockMvc.perform(delete("/api/eventos/0").with(csrf()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status", is(404)))
                .andExpect(jsonPath("$.mensagem", is("Registro não encontrado com o id: 0")));
    }

    @Test
    void deveValidarLimitesDePaginacaoEPaginaAlemDoTotal() throws Exception {
        mockMvc.perform(get("/api/eventos").param("page", "0").param("size", "100"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements", greaterThan(0)));

        mockMvc.perform(get("/api/eventos").param("page", "999").param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", empty()))
                .andExpect(jsonPath("$.totalElements", greaterThan(0)))
                .andExpect(jsonPath("$.totalPages", greaterThan(0)));

        mockMvc.perform(get("/api/eventos").param("size", "-1"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)))
                .andExpect(jsonPath("$.campos[0].campo", is("size")));
    }

    @Test
    void deveIgnorarCamposDesconhecidosExtrasNoJsonEmPostEPut() throws Exception {
        String postComExtras = """
                {
                  "participantes": "Equipe Alfa x Equipe Ômega",
                  "modalidade": "Basquete",
                  "dataHoraInicio": "2027-04-01T20:00:00",
                  "campoDesconhecido": "valorQualquer",
                  "status": "ENCERRADO",
                  "id": 987654
                }
                """;

        MvcResult postResult = mockMvc.perform(post("/api/eventos")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(postComExtras))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status", is("ABERTO")))
                .andReturn();

        EventoResponseDTO criado = objectMapper.readValue(
                postResult.getResponse().getContentAsString(),
                EventoResponseDTO.class);
        idsCriados.add(criado.id());

        String putComExtras = """
                {
                  "participantes": "Equipe Alfa x Equipe Beta",
                  "modalidade": "Basquete",
                  "dataHoraInicio": "2027-04-02T21:00:00",
                  "outroCampoExtra": 123,
                  "status": "CANCELADO"
                }
                """;

        mockMvc.perform(put("/api/eventos/{id}", criado.id())
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(putComExtras))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id", is(criado.id().intValue())))
                .andExpect(jsonPath("$.participantes", is("Equipe Alfa x Equipe Beta")))
                .andExpect(jsonPath("$.status", is("ABERTO")));
    }
}
