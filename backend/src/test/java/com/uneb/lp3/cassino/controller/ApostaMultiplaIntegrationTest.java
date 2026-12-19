package com.uneb.lp3.cassino.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.uneb.lp3.cassino.dto.ApostaRequestDTO;
import com.uneb.lp3.cassino.dto.ApostaResponseDTO;
import com.uneb.lp3.cassino.dto.ApostaSelecaoResponseDTO;
import com.uneb.lp3.cassino.dto.AuthUserResponseDTO;
import com.uneb.lp3.cassino.dto.CsrfResponseDTO;
import com.uneb.lp3.cassino.dto.EncerramentoEventoRequestDTO;
import com.uneb.lp3.cassino.dto.PageDTO;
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
import jakarta.servlet.http.Cookie;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.data.domain.Pageable;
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
class ApostaMultiplaIntegrationTest {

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
    void deveRegistrarApostaMultiplaDebitarCarteiraEBloquearExclusaoDeOpcaoVinculada() throws Exception {
        ApostadorFixture fixture = criarApostadorComUsuario("multok", new BigDecimal("200.00"));
        Evento ev1 = criarEventoNoBanco("Jogo 1", StatusEvento.ABERTO, LocalDateTime.now().plusDays(2));
        Evento ev2 = criarEventoNoBanco("Jogo 2", StatusEvento.ABERTO, LocalDateTime.now().plusDays(3));
        Evento ev3 = criarEventoNoBanco("Jogo 3", StatusEvento.ABERTO, LocalDateTime.now().plusDays(4));

        OpcaoAposta op1 = criarOpcaoNoBanco(ev1, "Vitória 1", new BigDecimal("2.15"));
        OpcaoAposta op2 = criarOpcaoNoBanco(ev2, "Vitória 2", new BigDecimal("1.85"));
        OpcaoAposta op3 = criarOpcaoNoBanco(ev3, "Vitória 3", new BigDecimal("3.10"));
        // 2.15 * 1.85 * 3.10 = 12.33025 -> HALF_UP = 12.33; 10.00 * 12.33 = 123.30

        SessaoAutenticada sessaoUser = autenticar(fixture.email(), "aposta123");

        MvcResult result = mockMvc.perform(comAutenticacaoECsrf(post("/api/apostas"), sessaoUser)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(ApostaRequestDTO.multipla(
                                List.of(op1.getId(), op2.getId(), op3.getId()),
                                new BigDecimal("10.00")))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id", notNullValue()))
                .andExpect(jsonPath("$.multipla", is(true)))
                .andExpect(jsonPath("$.eventoId", nullValue()))
                .andExpect(jsonPath("$.opcaoId", nullValue()))
                .andExpect(jsonPath("$.eventoParticipantes", nullValue()))
                .andExpect(jsonPath("$.opcaoDescricao", nullValue()))
                .andExpect(jsonPath("$.status", is("PENDENTE")))
                .andExpect(jsonPath("$.premio", nullValue()))
                .andReturn();

        ApostaResponseDTO criada = objectMapper.readValue(
                result.getResponse().getContentAsString(), ApostaResponseDTO.class);
        apostasCriadas.add(criada.id());

        assertThat(criada.multipla()).isTrue();
        assertThat(criada.valor()).isEqualByComparingTo("10.00");
        assertThat(criada.oddRegistrada()).isEqualByComparingTo("12.33");
        assertThat(criada.oddRegistrada().scale()).isEqualTo(2);
        assertThat(criada.retornoPotencial()).isEqualByComparingTo("123.30");
        assertThat(criada.selecoes()).hasSize(3);
        assertThat(criada.selecoes())
                .extracting(ApostaSelecaoResponseDTO::opcaoId)
                .containsExactly(op1.getId(), op2.getId(), op3.getId());
        assertThat(criada.selecoes())
                .allSatisfy(sel -> assertThat(sel.status()).isEqualTo(StatusAposta.PENDENTE));

        Apostador atualizado = apostadorRepository.findById(fixture.apostador().getId()).orElseThrow();
        assertThat(atualizado.getSaldo()).isEqualByComparingTo("190.00");

        List<Transacao> transacoes = transacaoRepository.buscarExtrato(
                fixture.apostador().getId(), TipoTransacao.APOSTA, null, null, Pageable.unpaged()).getContent();
        assertThat(transacoes).hasSize(1);
        assertThat(transacoes.get(0).getValor()).isEqualByComparingTo("10.00");
        assertThat(transacoes.get(0).getSaldoApos()).isEqualByComparingTo("190.00");
        assertThat(transacoes.get(0).getApostaId()).isEqualTo(criada.id());

        // Opção usada em aposta múltipla não pode ser excluída (409)
        SessaoAutenticada sessaoAdmin = autenticar("admin", "admin123");
        mockMvc.perform(comAutenticacaoECsrf(delete("/api/opcoes/{id}", op2.getId()), sessaoAdmin))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status", is(409)))
                .andExpect(jsonPath("$.mensagem",
                        is("Não é possível remover uma opção de aposta com apostas vinculadas")));
    }

    @ParameterizedTest
    @MethodSource("payloadsInvalidos400")
    void deveRetornar400ParaSelecoesInsuficientesOuMutuamenteExclusivas(String payloadJson, String campoEsperado)
            throws Exception {
        ApostadorFixture fixture = criarApostadorComUsuario("mult400", new BigDecimal("100.00"));
        SessaoAutenticada sessaoUser = autenticar(fixture.email(), "aposta123");

        mockMvc.perform(comAutenticacaoECsrf(post("/api/apostas"), sessaoUser)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payloadJson))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)))
                .andExpect(jsonPath("$.mensagem", is("Erro de validação nos dados enviados")))
                .andExpect(jsonPath("$.campos[*].campo", hasItem(campoEsperado)));

        assertThat(apostadorRepository.findById(fixture.apostador().getId()).orElseThrow().getSaldo())
                .isEqualByComparingTo("100.00");
    }

    @Test
    void deveRetornar409ParaOpcoesDoMesmoEventoOuOpcaoDuplicadaE404ParaOpcaoInexistente() throws Exception {
        ApostadorFixture fixture = criarApostadorComUsuario("multdup", new BigDecimal("100.00"));
        Evento ev1 = criarEventoNoBanco("Evento Único", StatusEvento.ABERTO, LocalDateTime.now().plusDays(2));
        OpcaoAposta op1a = criarOpcaoNoBanco(ev1, "Casa", new BigDecimal("2.00"));
        OpcaoAposta op1b = criarOpcaoNoBanco(ev1, "Visitante", new BigDecimal("3.00"));
        SessaoAutenticada sessaoUser = autenticar(fixture.email(), "aposta123");

        // Duas opções do mesmo evento -> 409
        mockMvc.perform(comAutenticacaoECsrf(post("/api/apostas"), sessaoUser)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(ApostaRequestDTO.multipla(
                                List.of(op1a.getId(), op1b.getId()), new BigDecimal("10.00")))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status", is(409)))
                .andExpect(jsonPath("$.mensagem", is("Não é possível selecionar mais de uma opção do mesmo evento")))
                .andExpect(jsonPath("$.campos", empty()));

        // Mesma opção duplicada [id, id] -> 409
        mockMvc.perform(comAutenticacaoECsrf(post("/api/apostas"), sessaoUser)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(ApostaRequestDTO.multipla(
                                List.of(op1a.getId(), op1a.getId()), new BigDecimal("10.00")))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status", is(409)))
                .andExpect(jsonPath("$.mensagem", is("Não é possível selecionar mais de uma opção do mesmo evento")));

        // Opção inexistente -> 404
        mockMvc.perform(comAutenticacaoECsrf(post("/api/apostas"), sessaoUser)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(ApostaRequestDTO.multipla(
                                List.of(op1a.getId(), 999999L), new BigDecimal("10.00")))))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status", is(404)))
                .andExpect(jsonPath("$.mensagem", is("Registro não encontrado com o id: 999999")));

        assertThat(apostadorRepository.findById(fixture.apostador().getId()).orElseThrow().getSaldo())
                .isEqualByComparingTo("100.00");
    }

    @ParameterizedTest
    @EnumSource(value = StatusEvento.class, names = {"ENCERRADO", "CANCELADO"})
    void deveRetornar409QuandoUmaSelecaoPertencerAEventoEncerradoOuCancelado(StatusEvento statusBloqueado)
            throws Exception {
        ApostadorFixture fixture = criarApostadorComUsuario("multev", new BigDecimal("100.00"));
        Evento evAberto = criarEventoNoBanco("Aberto", StatusEvento.ABERTO, LocalDateTime.now().plusDays(2));
        Evento evBloqueado = criarEventoNoBanco("Bloqueado", statusBloqueado, LocalDateTime.now().plusDays(2));
        OpcaoAposta opAberto = criarOpcaoNoBanco(evAberto, "Sim", new BigDecimal("2.00"));
        OpcaoAposta opBloqueado = criarOpcaoNoBanco(evBloqueado, "Não", new BigDecimal("2.00"));
        SessaoAutenticada sessaoUser = autenticar(fixture.email(), "aposta123");

        mockMvc.perform(comAutenticacaoECsrf(post("/api/apostas"), sessaoUser)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(ApostaRequestDTO.multipla(
                                List.of(opAberto.getId(), opBloqueado.getId()), new BigDecimal("20.00")))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status", is(409)))
                .andExpect(jsonPath("$.mensagem", is("Não é possível apostar em um evento que não está aberto")));

        assertThat(apostadorRepository.findById(fixture.apostador().getId()).orElseThrow().getSaldo())
                .isEqualByComparingTo("100.00");
    }

    @Test
    void deveRetornar409ParaEventoJaIniciadoSaldoInsuficienteLimiteDiarioEOverflowDeOdd() throws Exception {
        ApostadorFixture fixture = criarApostadorComUsuario("multrules", new BigDecimal("100.00"));
        Evento evAberto = criarEventoNoBanco("Futuro", StatusEvento.ABERTO, LocalDateTime.now().plusDays(2));
        Evento evIniciado = criarEventoNoBanco("Iniciado", StatusEvento.ABERTO, LocalDateTime.now().minusMinutes(5));
        Evento evOutro = criarEventoNoBanco("Outro Futuro", StatusEvento.ABERTO, LocalDateTime.now().plusDays(3));

        OpcaoAposta opAberto = criarOpcaoNoBanco(evAberto, "Casa", new BigDecimal("2.00"));
        OpcaoAposta opIniciado = criarOpcaoNoBanco(evIniciado, "Casa", new BigDecimal("2.00"));
        OpcaoAposta opOutro = criarOpcaoNoBanco(evOutro, "Casa", new BigDecimal("2.50"));

        SessaoAutenticada sessaoUser = autenticar(fixture.email(), "aposta123");

        // Evento já iniciado -> 409
        mockMvc.perform(comAutenticacaoECsrf(post("/api/apostas"), sessaoUser)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(ApostaRequestDTO.multipla(
                                List.of(opAberto.getId(), opIniciado.getId()), new BigDecimal("20.00")))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status", is(409)))
                .andExpect(jsonPath("$.mensagem", is("Não é possível apostar em um evento que já iniciou")));

        // Saldo insuficiente -> 409
        mockMvc.perform(comAutenticacaoECsrf(post("/api/apostas"), sessaoUser)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(ApostaRequestDTO.multipla(
                                List.of(opAberto.getId(), opOutro.getId()), new BigDecimal("150.00")))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status", is(409)))
                .andExpect(jsonPath("$.mensagem", is("Saldo insuficiente para realizar a aposta")));

        // Limite diário excedido -> 409
        mockMvc.perform(comAutenticacaoECsrf(
                        put("/api/apostadores/{id}/limite-diario", fixture.apostador().getId()), sessaoUser)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"valor\": 30.00}"))
                .andExpect(status().isOk());

        mockMvc.perform(comAutenticacaoECsrf(post("/api/apostas"), sessaoUser)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(ApostaRequestDTO.multipla(
                                List.of(opAberto.getId(), opOutro.getId()), new BigDecimal("40.00")))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status", is(409)))
                .andExpect(jsonPath("$.mensagem", is("Limite diário de apostas excedido")));

        // Overflow de odd combinada (sem 500!) -> 409
        mockMvc.perform(comAutenticacaoECsrf(
                        put("/api/apostadores/{id}/limite-diario", fixture.apostador().getId()), sessaoUser)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"valor\": null}"))
                .andExpect(status().isOk());

        List<Long> opcoesExtremas = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            Evento evExt = criarEventoNoBanco("Extremo " + i, StatusEvento.ABERTO, LocalDateTime.now().plusDays(5 + i));
            opcoesExtremas.add(criarOpcaoNoBanco(evExt, "Odd Maxima", new BigDecimal("999.99")).getId());
        }
        mockMvc.perform(comAutenticacaoECsrf(post("/api/apostas"), sessaoUser)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(ApostaRequestDTO.multipla(
                                opcoesExtremas, new BigDecimal("10.00")))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status", is(409)))
                .andExpect(jsonPath("$.mensagem",
                        is("A odd combinada ou o retorno potencial excede o limite máximo permitido")));

        assertThat(apostadorRepository.findById(fixture.apostador().getId()).orElseThrow().getSaldo())
                .isEqualByComparingTo("100.00");
    }

    @Test
    void deveLiquidarMultiplaComoGanhaApenasQuandoTodasSelecoesAtivasVencerem() throws Exception {
        ApostadorFixture fixture = criarApostadorComUsuario("multganha", new BigDecimal("100.00"));
        Evento ev1 = criarEventoNoBanco("Semi 1", StatusEvento.ABERTO, LocalDateTime.now().plusDays(2));
        Evento ev2 = criarEventoNoBanco("Semi 2", StatusEvento.ABERTO, LocalDateTime.now().plusDays(3));
        OpcaoAposta op1Win = criarOpcaoNoBanco(ev1, "Time 1", new BigDecimal("2.00"));
        criarOpcaoNoBanco(ev1, "Time 2", new BigDecimal("2.00"));
        OpcaoAposta op2Win = criarOpcaoNoBanco(ev2, "Time 3", new BigDecimal("3.00"));
        criarOpcaoNoBanco(ev2, "Time 4", new BigDecimal("2.00"));

        SessaoAutenticada sessaoUser = autenticar(fixture.email(), "aposta123");
        SessaoAutenticada sessaoAdmin = autenticar("admin", "admin123");

        ApostaResponseDTO aposta = registrarMultiplaViaApi(
                sessaoUser, List.of(op1Win.getId(), op2Win.getId()), new BigDecimal("20.00"));
        // 2.00 * 3.00 = 6.00; 20.00 * 6.00 = 120.00

        // Encerra evento 1 com vitória de op1Win -> aposta permanece PENDENTE e sem pagamento
        mockMvc.perform(comAutenticacaoECsrf(post("/api/eventos/{id}/encerramento", ev1.getId()), sessaoAdmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new EncerramentoEventoRequestDTO(op1Win.getId()))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ganhas", is(0)))
                .andExpect(jsonPath("$.perdidas", is(0)));

        ApostaResponseDTO aposEv1 = consultarUnicaApostaDoUsuario(sessaoUser);
        assertThat(aposEv1.status()).isEqualTo(StatusAposta.PENDENTE);
        assertThat(aposEv1.premio()).isNull();
        assertThat(aposEv1.selecoes().get(0).status()).isEqualTo(StatusAposta.GANHA);
        assertThat(aposEv1.selecoes().get(1).status()).isEqualTo(StatusAposta.PENDENTE);
        assertThat(apostadorRepository.findById(fixture.apostador().getId()).orElseThrow().getSaldo())
                .isEqualByComparingTo("80.00");

        // Encerra evento 2 com vitória de op2Win -> aposta liquida como GANHA e credita PREMIO de 120.00
        mockMvc.perform(comAutenticacaoECsrf(post("/api/eventos/{id}/encerramento", ev2.getId()), sessaoAdmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new EncerramentoEventoRequestDTO(op2Win.getId()))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ganhas", is(1)))
                .andExpect(jsonPath("$.perdidas", is(0)));

        ApostaResponseDTO aposEv2 = consultarUnicaApostaDoUsuario(sessaoUser);
        assertThat(aposEv2.id()).isEqualTo(aposta.id());
        assertThat(aposEv2.status()).isEqualTo(StatusAposta.GANHA);
        assertThat(aposEv2.premio()).isEqualByComparingTo("120.00");
        assertThat(aposEv2.selecoes())
                .allSatisfy(sel -> assertThat(sel.status()).isEqualTo(StatusAposta.GANHA));
        assertThat(apostadorRepository.findById(fixture.apostador().getId()).orElseThrow().getSaldo())
                .isEqualByComparingTo("200.00");

        List<Transacao> premios = transacaoRepository.buscarExtrato(
                fixture.apostador().getId(), TipoTransacao.PREMIO, null, null, Pageable.unpaged()).getContent();
        assertThat(premios).hasSize(1);
        assertThat(premios.get(0).getValor()).isEqualByComparingTo("120.00");
    }

    @Test
    void deveLiquidarMultiplaComoPerdidaNaPrimeiraDerrotaENaoRepagarAoVencerOutraSelecao() throws Exception {
        ApostadorFixture fixture = criarApostadorComUsuario("multperde", new BigDecimal("100.00"));
        Evento ev1 = criarEventoNoBanco("Partida 1", StatusEvento.ABERTO, LocalDateTime.now().plusDays(2));
        Evento ev2 = criarEventoNoBanco("Partida 2", StatusEvento.ABERTO, LocalDateTime.now().plusDays(3));
        OpcaoAposta op1Apostada = criarOpcaoNoBanco(ev1, "Time A", new BigDecimal("2.00"));
        OpcaoAposta op1Vencedora = criarOpcaoNoBanco(ev1, "Time B", new BigDecimal("2.20"));
        OpcaoAposta op2Apostada = criarOpcaoNoBanco(ev2, "Time C", new BigDecimal("2.50"));

        SessaoAutenticada sessaoUser = autenticar(fixture.email(), "aposta123");
        SessaoAutenticada sessaoAdmin = autenticar("admin", "admin123");

        registrarMultiplaViaApi(sessaoUser, List.of(op1Apostada.getId(), op2Apostada.getId()), new BigDecimal("30.00"));

        // Evento 1 perde -> múltipla imediatamente vira PERDIDA
        mockMvc.perform(comAutenticacaoECsrf(post("/api/eventos/{id}/encerramento", ev1.getId()), sessaoAdmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new EncerramentoEventoRequestDTO(op1Vencedora.getId()))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ganhas", is(0)))
                .andExpect(jsonPath("$.perdidas", is(1)));

        // Evento 2 vence -> seleção 2 vira GANHA, mas aposta já PERDIDA não é alterada nem paga (RN04)
        mockMvc.perform(comAutenticacaoECsrf(post("/api/eventos/{id}/encerramento", ev2.getId()), sessaoAdmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new EncerramentoEventoRequestDTO(op2Apostada.getId()))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ganhas", is(0)))
                .andExpect(jsonPath("$.perdidas", is(0)));

        ApostaResponseDTO finalDto = consultarUnicaApostaDoUsuario(sessaoUser);
        assertThat(finalDto.status()).isEqualTo(StatusAposta.PERDIDA);
        assertThat(finalDto.premio()).isNull();
        assertThat(finalDto.selecoes().get(0).status()).isEqualTo(StatusAposta.PERDIDA);
        assertThat(finalDto.selecoes().get(1).status()).isEqualTo(StatusAposta.GANHA);
        assertThat(apostadorRepository.findById(fixture.apostador().getId()).orElseThrow().getSaldo())
                .isEqualByComparingTo("70.00");
        assertThat(transacaoRepository.buscarExtrato(
                fixture.apostador().getId(), TipoTransacao.PREMIO, null, null, Pageable.unpaged()).getContent())
                .isEmpty();
    }

    @Test
    void deveRecalcularOddAoCancelarUmEventoELiquidarComNovaOddQuandoOutroVencer() throws Exception {
        ApostadorFixture fixture = criarApostadorComUsuario("multcanc1", new BigDecimal("100.00"));
        Evento ev1 = criarEventoNoBanco("Cancelado 1", StatusEvento.ABERTO, LocalDateTime.now().plusDays(2));
        Evento ev2 = criarEventoNoBanco("Vencedor 2", StatusEvento.ABERTO, LocalDateTime.now().plusDays(3));
        OpcaoAposta op1 = criarOpcaoNoBanco(ev1, "Casa 1", new BigDecimal("2.00"));
        OpcaoAposta op2 = criarOpcaoNoBanco(ev2, "Casa 2", new BigDecimal("3.00"));

        SessaoAutenticada sessaoUser = autenticar(fixture.email(), "aposta123");
        SessaoAutenticada sessaoAdmin = autenticar("admin", "admin123");

        registrarMultiplaViaApi(sessaoUser, List.of(op1.getId(), op2.getId()), new BigDecimal("10.00"));

        // Cancela evento 1 -> apenas seleção 1 vira ANULADA; aposta fica PENDENTE com odd recalculada = 3.00
        mockMvc.perform(comAutenticacaoECsrf(post("/api/eventos/{id}/cancelamento", ev1.getId()), sessaoAdmin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.anuladas", is(0)));

        ApostaResponseDTO aposCancelamento = consultarUnicaApostaDoUsuario(sessaoUser);
        assertThat(aposCancelamento.status()).isEqualTo(StatusAposta.PENDENTE);
        assertThat(aposCancelamento.oddRegistrada()).isEqualByComparingTo("3.00");
        assertThat(aposCancelamento.retornoPotencial()).isEqualByComparingTo("30.00");
        assertThat(aposCancelamento.selecoes().get(0).status()).isEqualTo(StatusAposta.ANULADA);
        assertThat(aposCancelamento.selecoes().get(1).status()).isEqualTo(StatusAposta.PENDENTE);

        // Encerra evento 2 com vitória de op2 -> liquida com nova odd 3.00 (prêmio 30.00)
        mockMvc.perform(comAutenticacaoECsrf(post("/api/eventos/{id}/encerramento", ev2.getId()), sessaoAdmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new EncerramentoEventoRequestDTO(op2.getId()))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ganhas", is(1)));

        ApostaResponseDTO finalDto = consultarUnicaApostaDoUsuario(sessaoUser);
        assertThat(finalDto.status()).isEqualTo(StatusAposta.GANHA);
        assertThat(finalDto.premio()).isEqualByComparingTo("30.00");
        assertThat(apostadorRepository.findById(fixture.apostador().getId()).orElseThrow().getSaldo())
                .isEqualByComparingTo("120.00");
    }

    @Test
    void deveLiquidarImediatamenteComoGanhaQuandoCancelarUnicaSelecaoPendenteRestanteAposOutraJaVencida()
            throws Exception {
        ApostadorFixture fixture = criarApostadorComUsuario("multcancwin", new BigDecimal("100.00"));
        Evento ev1 = criarEventoNoBanco("Ja Venceu", StatusEvento.ABERTO, LocalDateTime.now().plusDays(2));
        Evento ev2 = criarEventoNoBanco("Sera Cancelado", StatusEvento.ABERTO, LocalDateTime.now().plusDays(3));
        OpcaoAposta op1 = criarOpcaoNoBanco(ev1, "Casa 1", new BigDecimal("2.50"));
        OpcaoAposta op2 = criarOpcaoNoBanco(ev2, "Casa 2", new BigDecimal("4.00"));

        SessaoAutenticada sessaoUser = autenticar(fixture.email(), "aposta123");
        SessaoAutenticada sessaoAdmin = autenticar("admin", "admin123");

        registrarMultiplaViaApi(sessaoUser, List.of(op1.getId(), op2.getId()), new BigDecimal("10.00"));

        // Evento 1 vence primeiro (aposta segue PENDENTE esperando ev2)
        mockMvc.perform(comAutenticacaoECsrf(post("/api/eventos/{id}/encerramento", ev1.getId()), sessaoAdmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new EncerramentoEventoRequestDTO(op1.getId()))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ganhas", is(0)));

        // Evento 2 é cancelado -> única seleção ativa restante já é GANHA -> liquida imediatamente como GANHA (25.00)
        mockMvc.perform(comAutenticacaoECsrf(post("/api/eventos/{id}/cancelamento", ev2.getId()), sessaoAdmin))
                .andExpect(status().isOk());

        ApostaResponseDTO finalDto = consultarUnicaApostaDoUsuario(sessaoUser);
        assertThat(finalDto.status()).isEqualTo(StatusAposta.GANHA);
        assertThat(finalDto.oddRegistrada()).isEqualByComparingTo("2.50");
        assertThat(finalDto.premio()).isEqualByComparingTo("25.00");
        assertThat(finalDto.selecoes().get(0).status()).isEqualTo(StatusAposta.GANHA);
        assertThat(finalDto.selecoes().get(1).status()).isEqualTo(StatusAposta.ANULADA);
        assertThat(apostadorRepository.findById(fixture.apostador().getId()).orElseThrow().getSaldo())
                .isEqualByComparingTo("115.00");

        List<Transacao> premios = transacaoRepository.buscarExtrato(
                fixture.apostador().getId(), TipoTransacao.PREMIO, null, null, Pageable.unpaged()).getContent();
        assertThat(premios).hasSize(1);
        assertThat(premios.get(0).getValor()).isEqualByComparingTo("25.00");
    }

    @Test
    void deveAnularMultiplaEEstornarValorIntegralQuandoTodosEventosForemCancelados() throws Exception {
        ApostadorFixture fixture = criarApostadorComUsuario("multcanctudo", new BigDecimal("100.00"));
        Evento ev1 = criarEventoNoBanco("Cancelado A", StatusEvento.ABERTO, LocalDateTime.now().plusDays(2));
        Evento ev2 = criarEventoNoBanco("Cancelado B", StatusEvento.ABERTO, LocalDateTime.now().plusDays(3));
        OpcaoAposta op1 = criarOpcaoNoBanco(ev1, "Casa A", new BigDecimal("2.00"));
        OpcaoAposta op2 = criarOpcaoNoBanco(ev2, "Casa B", new BigDecimal("3.00"));

        SessaoAutenticada sessaoUser = autenticar(fixture.email(), "aposta123");
        SessaoAutenticada sessaoAdmin = autenticar("admin", "admin123");

        registrarMultiplaViaApi(sessaoUser, List.of(op1.getId(), op2.getId()), new BigDecimal("25.00"));
        assertThat(apostadorRepository.findById(fixture.apostador().getId()).orElseThrow().getSaldo())
                .isEqualByComparingTo("75.00");

        // Cancela evento 1 -> ainda há 1 seleção ativa
        mockMvc.perform(comAutenticacaoECsrf(post("/api/eventos/{id}/cancelamento", ev1.getId()), sessaoAdmin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.anuladas", is(0)));

        // Cancela evento 2 -> todas seleções ANULADA -> aposta ANULADA + ESTORNO de 25.00
        mockMvc.perform(comAutenticacaoECsrf(post("/api/eventos/{id}/cancelamento", ev2.getId()), sessaoAdmin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.anuladas", is(1)));

        ApostaResponseDTO finalDto = consultarUnicaApostaDoUsuario(sessaoUser);
        assertThat(finalDto.status()).isEqualTo(StatusAposta.ANULADA);
        assertThat(finalDto.premio()).isNull();
        assertThat(finalDto.selecoes())
                .allSatisfy(sel -> assertThat(sel.status()).isEqualTo(StatusAposta.ANULADA));
        assertThat(apostadorRepository.findById(fixture.apostador().getId()).orElseThrow().getSaldo())
                .isEqualByComparingTo("100.00");

        List<Transacao> estornos = transacaoRepository.buscarExtrato(
                fixture.apostador().getId(), TipoTransacao.ESTORNO, null, null, Pageable.unpaged()).getContent();
        assertThat(estornos).hasSize(1);
        assertThat(estornos.get(0).getValor()).isEqualByComparingTo("25.00");
        assertThat(estornos.get(0).getSaldoApos()).isEqualByComparingTo("100.00");
    }

    private static Stream<org.junit.jupiter.params.provider.Arguments> payloadsInvalidos400() {
        return Stream.of(
                org.junit.jupiter.params.provider.Arguments.of(
                        "{\"opcaoIds\": [], \"valor\": 10.00}", "opcaoIds"),
                org.junit.jupiter.params.provider.Arguments.of(
                        "{\"opcaoIds\": [1], \"valor\": 10.00}", "opcaoIds"),
                org.junit.jupiter.params.provider.Arguments.of(
                        "{\"opcaoId\": 1, \"opcaoIds\": [1, 2], \"valor\": 10.00}", "opcaoIds")
        );
    }

    private ApostaResponseDTO registrarMultiplaViaApi(
            SessaoAutenticada sessaoUser,
            List<Long> opcaoIds,
            BigDecimal valor) throws Exception {
        MvcResult result = mockMvc.perform(comAutenticacaoECsrf(post("/api/apostas"), sessaoUser)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(ApostaRequestDTO.multipla(opcaoIds, valor))))
                .andExpect(status().isCreated())
                .andReturn();

        ApostaResponseDTO criada = objectMapper.readValue(
                result.getResponse().getContentAsString(), ApostaResponseDTO.class);
        apostasCriadas.add(criada.id());
        return criada;
    }

    private ApostaResponseDTO consultarUnicaApostaDoUsuario(SessaoAutenticada sessaoUser) throws Exception {
        MvcResult result = mockMvc.perform(get("/api/apostas").session(sessaoUser.session()))
                .andExpect(status().isOk())
                .andReturn();
        PageDTO<ApostaResponseDTO> pagina = objectMapper.readValue(
                result.getResponse().getContentAsString(),
                new TypeReference<PageDTO<ApostaResponseDTO>>() {});
        assertThat(pagina.content()).hasSize(1);
        return pagina.content().get(0);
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
