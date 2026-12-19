package com.uneb.lp3.cassino.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.uneb.lp3.cassino.dto.ApostaRequestDTO;
import com.uneb.lp3.cassino.dto.ApostaResponseDTO;
import com.uneb.lp3.cassino.dto.AuthUserResponseDTO;
import com.uneb.lp3.cassino.dto.CancelamentoResumoResponseDTO;
import com.uneb.lp3.cassino.dto.CsrfResponseDTO;
import com.uneb.lp3.cassino.dto.EncerramentoEventoRequestDTO;
import com.uneb.lp3.cassino.dto.LiquidacaoResumoResponseDTO;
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
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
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
import tools.jackson.databind.ObjectMapper;

@SpringBootTest
@AutoConfigureMockMvc
class LiquidacaoConcurrencyRegressionTest {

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

    @ParameterizedTest
    @MethodSource("casosArredondamentoHalfUp")
    void deveAplicarArredondamentoHalfUpEmRetornoPotencialEPremioDeLiquidacao(
            String valorStr,
            String oddStr,
            String esperadoStr) throws Exception {
        ApostadorFixture fixture = criarApostadorComUsuario("d5_single", new BigDecimal("100.00"));
        Evento evento = criarEventoNoBanco(StatusEvento.ABERTO, LocalDateTime.now().plusDays(2));
        OpcaoAposta opcao = criarOpcaoNoBanco(evento, "Vitória", new BigDecimal(oddStr));
        SessaoAutenticada sessaoUser = autenticar(fixture.email(), "aposta123");

        ApostaResponseDTO aposta = apostarViaApi(sessaoUser, opcao.getId(), new BigDecimal(valorStr));
        assertThat(aposta.retornoPotencial()).isEqualByComparingTo(esperadoStr);
        assertThat(aposta.retornoPotencial().scale()).isEqualTo(2);

        SessaoAutenticada sessaoAdmin = autenticar("admin", "admin123");
        MvcResult result = mockMvc.perform(comAutenticacaoECsrf(
                        post("/api/eventos/{id}/encerramento", evento.getId()), sessaoAdmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new EncerramentoEventoRequestDTO(opcao.getId()))))
                .andExpect(status().isOk())
                .andReturn();

        LiquidacaoResumoResponseDTO resumo = objectMapper.readValue(
                result.getResponse().getContentAsString(), LiquidacaoResumoResponseDTO.class);
        assertThat(resumo.totalPago()).isEqualByComparingTo(esperadoStr);

        Aposta apostaBanco = apostaRepository.findById(aposta.id()).orElseThrow();
        assertThat(apostaBanco.getStatus()).isEqualTo(StatusAposta.GANHA);
        assertThat(apostaBanco.getPremio()).isEqualByComparingTo(esperadoStr);

        BigDecimal saldoEsperado = new BigDecimal("100.00")
                .subtract(new BigDecimal(valorStr))
                .add(new BigDecimal(esperadoStr));
        assertThat(apostadorRepository.findById(fixture.apostador().getId()).orElseThrow().getSaldo())
                .isEqualByComparingTo(saldoEsperado);
    }

    @Test
    void deveAcumularTotalPagoSomandoPremiosArredondadosIndividualmente() throws Exception {
        // 1.05 * 1.30 = 1.365 -> 1.37 (HALF_EVEN daria 1.36)
        // 1.05 * 1.70 = 1.785 -> 1.79 (HALF_EVEN daria 1.78)
        // 3.33 * 1.50 = 4.995 -> 5.00
        // 1.01 * 1.55 = 1.5655 -> 1.57
        // Soma individual arredondada = 1.37 + 1.79 + 5.00 + 1.57 = 9.73
        // (Soma bruta seria 9.7105 -> 9.71, diferente de 9.73)
        ApostadorFixture f1 = criarApostadorComUsuario("d5_acc1", new BigDecimal("50.00"));
        ApostadorFixture f2 = criarApostadorComUsuario("d5_acc2", new BigDecimal("50.00"));
        ApostadorFixture f3 = criarApostadorComUsuario("d5_acc3", new BigDecimal("50.00"));
        ApostadorFixture f4 = criarApostadorComUsuario("d5_acc4", new BigDecimal("50.00"));

        Evento evento = criarEventoNoBanco(StatusEvento.ABERTO, LocalDateTime.now().plusDays(2));
        OpcaoAposta opcaoVencedora = criarOpcaoNoBanco(evento, "Vitória", new BigDecimal("1.30"));

        Aposta a1 = salvarApostaNoBanco(f1.apostador(), opcaoVencedora, new BigDecimal("1.05"), new BigDecimal("1.30"), null, StatusAposta.PENDENTE);
        Aposta a2 = salvarApostaNoBanco(f2.apostador(), opcaoVencedora, new BigDecimal("1.05"), new BigDecimal("1.70"), null, StatusAposta.PENDENTE);
        Aposta a3 = salvarApostaNoBanco(f3.apostador(), opcaoVencedora, new BigDecimal("3.33"), new BigDecimal("1.50"), null, StatusAposta.PENDENTE);
        Aposta a4 = salvarApostaNoBanco(f4.apostador(), opcaoVencedora, new BigDecimal("1.01"), new BigDecimal("1.55"), null, StatusAposta.PENDENTE);

        SessaoAutenticada sessaoAdmin = autenticar("admin", "admin123");
        MvcResult result = mockMvc.perform(comAutenticacaoECsrf(
                        post("/api/eventos/{id}/encerramento", evento.getId()), sessaoAdmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new EncerramentoEventoRequestDTO(opcaoVencedora.getId()))))
                .andExpect(status().isOk())
                .andReturn();

        LiquidacaoResumoResponseDTO resumo = objectMapper.readValue(
                result.getResponse().getContentAsString(), LiquidacaoResumoResponseDTO.class);

        assertThat(resumo.ganhas()).isEqualTo(4L);
        assertThat(resumo.perdidas()).isZero();
        assertThat(resumo.totalPago()).isEqualByComparingTo("9.73");
        assertThat(apostaRepository.findById(a1.getId()).orElseThrow().getPremio()).isEqualByComparingTo("1.37");
        assertThat(apostaRepository.findById(a2.getId()).orElseThrow().getPremio()).isEqualByComparingTo("1.79");
        assertThat(apostaRepository.findById(a3.getId()).orElseThrow().getPremio()).isEqualByComparingTo("5.00");
        assertThat(apostaRepository.findById(a4.getId()).orElseThrow().getPremio()).isEqualByComparingTo("1.57");
    }

    @ParameterizedTest
    @ValueSource(strings = {"1.005", "10.123", "10.000", "1000.000"})
    void deveRejeitarCom400ValoresComMaisDeDuasCasasDecimaisNaEntradaJson(String valorJson) throws Exception {
        ApostadorFixture fixture = criarApostadorComUsuario("scale400", new BigDecimal("500.00"));
        Evento evento = criarEventoNoBanco(StatusEvento.ABERTO, LocalDateTime.now().plusDays(2));
        OpcaoAposta opcao = criarOpcaoNoBanco(evento, "Vitória", new BigDecimal("2.00"));
        SessaoAutenticada sessaoUser = autenticar(fixture.email(), "aposta123");

        String body = """
                { "opcaoId": %d, "valor": %s }
                """.formatted(opcao.getId(), valorJson);

        mockMvc.perform(comAutenticacaoECsrf(post("/api/apostas"), sessaoUser)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)));

        assertThat(apostadorRepository.findById(fixture.apostador().getId()).orElseThrow().getSaldo())
                .isEqualByComparingTo("500.00");
        assertThat(apostaRepository.existsByApostadorId(fixture.apostador().getId())).isFalse();
    }

    @Test
    void deveRejeitarApostaCom409QuandoEventoIniciouHaUmMilissegundo() throws Exception {
        ApostadorFixture fixture = criarApostadorComUsuario("ms1", new BigDecimal("100.00"));
        Evento evento = criarEventoNoBanco(StatusEvento.ABERTO, LocalDateTime.now().minusNanos(1_000_000));
        OpcaoAposta opcao = criarOpcaoNoBanco(evento, "Vitória", new BigDecimal("2.00"));
        SessaoAutenticada sessaoUser = autenticar(fixture.email(), "aposta123");

        mockMvc.perform(comAutenticacaoECsrf(post("/api/apostas"), sessaoUser)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ApostaRequestDTO(opcao.getId(), new BigDecimal("10.00")))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status", is(409)))
                .andExpect(jsonPath("$.mensagem", is("Não é possível apostar em um evento que já iniciou")));

        assertThat(apostaRepository.existsByApostadorId(fixture.apostador().getId())).isFalse();
    }

    @Test
    void deveImpedirDuplaLiquidacaoConcorrenteEmMultiplasIteracoesComThreadsReais() throws Exception {
        for (int iter = 0; iter < 5; iter++) {
            ApostadorFixture a1 = criarApostadorComUsuario("conc_enc1_" + iter, new BigDecimal("100.00"));
            ApostadorFixture a2 = criarApostadorComUsuario("conc_enc2_" + iter, new BigDecimal("100.00"));
            Evento evento = criarEventoNoBanco(StatusEvento.ABERTO, LocalDateTime.now().plusDays(2));
            OpcaoAposta opcaoVenc = criarOpcaoNoBanco(evento, "Vitória", new BigDecimal("2.55"));
            OpcaoAposta opcaoPerd = criarOpcaoNoBanco(evento, "Derrota", new BigDecimal("3.00"));

            SessaoAutenticada s1 = autenticar(a1.email(), "aposta123");
            SessaoAutenticada s2 = autenticar(a2.email(), "aposta123");
            ApostaResponseDTO betWin = apostarViaApi(s1, opcaoVenc.getId(), new BigDecimal("10.01")); // premio = 25.53
            ApostaResponseDTO betLose = apostarViaApi(s2, opcaoPerd.getId(), new BigDecimal("20.00"));

            int threads = 4;
            List<SessaoAutenticada> adminSessions = new ArrayList<>();
            for (int t = 0; t < threads; t++) {
                adminSessions.add(autenticar("admin", "admin123"));
            }

            CountDownLatch prontas = new CountDownLatch(threads);
            CountDownLatch largada = new CountDownLatch(1);
            ExecutorService pool = Executors.newFixedThreadPool(threads);
            List<Future<Integer>> futures = new ArrayList<>();

            try {
                for (int t = 0; t < threads; t++) {
                    SessaoAutenticada adminSess = adminSessions.get(t);
                    futures.add(pool.submit(() -> {
                        prontas.countDown();
                        assertThat(largada.await(5, TimeUnit.SECONDS)).isTrue();
                        MvcResult res = mockMvc.perform(comAutenticacaoECsrf(
                                        post("/api/eventos/{id}/encerramento", evento.getId()), adminSess)
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(objectMapper.writeValueAsString(
                                                new EncerramentoEventoRequestDTO(opcaoVenc.getId()))))
                                .andReturn();
                        return res.getResponse().getStatus();
                    }));
                }

                assertThat(prontas.await(5, TimeUnit.SECONDS)).isTrue();
                largada.countDown();

                List<Integer> statuses = new ArrayList<>();
                for (Future<Integer> f : futures) {
                    statuses.add(f.get(15, TimeUnit.SECONDS));
                }

                assertThat(statuses.stream().filter(s -> s == 200).count()).isEqualTo(1L);
                assertThat(statuses.stream().filter(s -> s == 409).count()).isEqualTo(threads - 1L);
            } finally {
                pool.shutdownNow();
            }

            assertThat(eventoRepository.findById(evento.getId()).orElseThrow().getStatus())
                    .isEqualTo(StatusEvento.ENCERRADO);
            assertThat(apostaRepository.findById(betWin.id()).orElseThrow().getStatus())
                    .isEqualTo(StatusAposta.GANHA);
            assertThat(apostaRepository.findById(betLose.id()).orElseThrow().getStatus())
                    .isEqualTo(StatusAposta.PERDIDA);

            assertThat(apostadorRepository.findById(a1.apostador().getId()).orElseThrow().getSaldo())
                    .isEqualByComparingTo("115.52"); // 100 - 10.01 + 25.53
            assertThat(apostadorRepository.findById(a2.apostador().getId()).orElseThrow().getSaldo())
                    .isEqualByComparingTo("80.00");

            List<Transacao> premios = transacaoRepository.buscarExtrato(
                    a1.apostador().getId(), TipoTransacao.PREMIO, null, null, Pageable.unpaged()).getContent();
            assertThat(premios).hasSize(1);
            assertThat(premios.get(0).getValor()).isEqualByComparingTo("25.53");
        }
    }

    @Test
    void deveManterConsistenciaEmCorridaEntreEncerramentoECancelamento() throws Exception {
        for (int iter = 0; iter < 5; iter++) {
            ApostadorFixture a1 = criarApostadorComUsuario("race_ec1_" + iter, new BigDecimal("100.00"));
            ApostadorFixture a2 = criarApostadorComUsuario("race_ec2_" + iter, new BigDecimal("100.00"));
            Evento evento = criarEventoNoBanco(StatusEvento.ABERTO, LocalDateTime.now().plusDays(2));
            OpcaoAposta opWin = criarOpcaoNoBanco(evento, "Vitória", new BigDecimal("2.00"));
            OpcaoAposta opLose = criarOpcaoNoBanco(evento, "Empate", new BigDecimal("3.00"));

            SessaoAutenticada s1 = autenticar(a1.email(), "aposta123");
            SessaoAutenticada s2 = autenticar(a2.email(), "aposta123");
            ApostaResponseDTO bet1 = apostarViaApi(s1, opWin.getId(), new BigDecimal("20.00"));
            ApostaResponseDTO bet2 = apostarViaApi(s2, opLose.getId(), new BigDecimal("30.00"));

            SessaoAutenticada adminEnc = autenticar("admin", "admin123");
            SessaoAutenticada adminCanc = autenticar("admin", "admin123");

            CountDownLatch prontas = new CountDownLatch(2);
            CountDownLatch largada = new CountDownLatch(1);
            ExecutorService pool = Executors.newFixedThreadPool(2);

            try {
                Future<Integer> fEnc = pool.submit(() -> {
                    prontas.countDown();
                    assertThat(largada.await(5, TimeUnit.SECONDS)).isTrue();
                    return mockMvc.perform(comAutenticacaoECsrf(
                                    post("/api/eventos/{id}/encerramento", evento.getId()), adminEnc)
                                    .contentType(MediaType.APPLICATION_JSON)
                                    .content(objectMapper.writeValueAsString(
                                            new EncerramentoEventoRequestDTO(opWin.getId()))))
                            .andReturn().getResponse().getStatus();
                });

                Future<Integer> fCanc = pool.submit(() -> {
                    prontas.countDown();
                    assertThat(largada.await(5, TimeUnit.SECONDS)).isTrue();
                    return mockMvc.perform(comAutenticacaoECsrf(
                                    post("/api/eventos/{id}/cancelamento", evento.getId()), adminCanc))
                            .andReturn().getResponse().getStatus();
                });

                assertThat(prontas.await(5, TimeUnit.SECONDS)).isTrue();
                largada.countDown();

                int stEnc = fEnc.get(15, TimeUnit.SECONDS);
                int stCanc = fCanc.get(15, TimeUnit.SECONDS);

                assertThat(List.of(stEnc, stCanc)).containsExactlyInAnyOrder(200, 409);

                StatusEvento statusFinal = eventoRepository.findById(evento.getId()).orElseThrow().getStatus();
                Aposta b1 = apostaRepository.findById(bet1.id()).orElseThrow();
                Aposta b2 = apostaRepository.findById(bet2.id()).orElseThrow();
                Apostador ap1 = apostadorRepository.findById(a1.apostador().getId()).orElseThrow();
                Apostador ap2 = apostadorRepository.findById(a2.apostador().getId()).orElseThrow();

                if (stEnc == 200) {
                    assertThat(statusFinal).isEqualTo(StatusEvento.ENCERRADO);
                    assertThat(b1.getStatus()).isEqualTo(StatusAposta.GANHA);
                    assertThat(b2.getStatus()).isEqualTo(StatusAposta.PERDIDA);
                    assertThat(ap1.getSaldo()).isEqualByComparingTo("120.00");
                    assertThat(ap2.getSaldo()).isEqualByComparingTo("70.00");
                    assertThat(transacaoRepository.buscarExtrato(
                            ap1.getId(), TipoTransacao.ESTORNO, null, null, Pageable.unpaged()).getContent()).isEmpty();
                } else {
                    assertThat(statusFinal).isEqualTo(StatusEvento.CANCELADO);
                    assertThat(b1.getStatus()).isEqualTo(StatusAposta.ANULADA);
                    assertThat(b2.getStatus()).isEqualTo(StatusAposta.ANULADA);
                    assertThat(ap1.getSaldo()).isEqualByComparingTo("100.00");
                    assertThat(ap2.getSaldo()).isEqualByComparingTo("100.00");
                    assertThat(transacaoRepository.buscarExtrato(
                            ap1.getId(), TipoTransacao.PREMIO, null, null, Pageable.unpaged()).getContent()).isEmpty();
                }
            } finally {
                pool.shutdownNow();
            }
        }
    }

    @Test
    void deveImpedirApostasOrfasPendentesEmCorridaComEncerramentoECancelamento() throws Exception {
        for (int iter = 0; iter < 5; iter++) {
            boolean testarEncerramento = (iter % 2 == 0);
            Evento evento = criarEventoNoBanco(StatusEvento.ABERTO, LocalDateTime.now().plusDays(2));
            OpcaoAposta op = criarOpcaoNoBanco(evento, "Vitória", new BigDecimal("2.50"));

            int numBettors = 4;
            List<ApostadorFixture> fixtures = new ArrayList<>();
            List<SessaoAutenticada> sessoes = new ArrayList<>();
            for (int i = 0; i < numBettors; i++) {
                ApostadorFixture f = criarApostadorComUsuario("race_bet_" + iter + "_" + i, new BigDecimal("100.00"));
                fixtures.add(f);
                sessoes.add(autenticar(f.email(), "aposta123"));
            }
            SessaoAutenticada adminSess = autenticar("admin", "admin123");

            CountDownLatch prontas = new CountDownLatch(numBettors + 1);
            CountDownLatch largada = new CountDownLatch(1);
            ExecutorService pool = Executors.newFixedThreadPool(numBettors + 1);
            List<Future<Integer>> betFutures = new ArrayList<>();

            try {
                for (int i = 0; i < numBettors; i++) {
                    SessaoAutenticada s = sessoes.get(i);
                    betFutures.add(pool.submit(() -> {
                        prontas.countDown();
                        assertThat(largada.await(5, TimeUnit.SECONDS)).isTrue();
                        return mockMvc.perform(comAutenticacaoECsrf(post("/api/apostas"), s)
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(objectMapper.writeValueAsString(
                                                new ApostaRequestDTO(op.getId(), new BigDecimal("20.00")))))
                                .andReturn().getResponse().getStatus();
                    }));
                }

                Future<Integer> adminFuture = pool.submit(() -> {
                    prontas.countDown();
                    assertThat(largada.await(5, TimeUnit.SECONDS)).isTrue();
                    if (testarEncerramento) {
                        return mockMvc.perform(comAutenticacaoECsrf(
                                        post("/api/eventos/{id}/encerramento", evento.getId()), adminSess)
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(objectMapper.writeValueAsString(
                                                new EncerramentoEventoRequestDTO(op.getId()))))
                                .andReturn().getResponse().getStatus();
                    } else {
                        return mockMvc.perform(comAutenticacaoECsrf(
                                        post("/api/eventos/{id}/cancelamento", evento.getId()), adminSess))
                                .andReturn().getResponse().getStatus();
                    }
                });

                assertThat(prontas.await(5, TimeUnit.SECONDS)).isTrue();
                largada.countDown();

                assertThat(adminFuture.get(15, TimeUnit.SECONDS)).isEqualTo(200);
                for (Future<Integer> bf : betFutures) {
                    int status = bf.get(15, TimeUnit.SECONDS);
                    assertThat(status).isIn(201, 409);
                }
            } finally {
                pool.shutdownNow();
            }

            // ZERO orphan PENDENTE bets on the closed/cancelled event
            List<Aposta> pendentesRestantes = apostaRepository.buscarPorEventoEStatus(evento.getId(), StatusAposta.PENDENTE);
            assertThat(pendentesRestantes).isEmpty();

            StatusEvento statusEsperadoEvento = testarEncerramento ? StatusEvento.ENCERRADO : StatusEvento.CANCELADO;
            assertThat(eventoRepository.findById(evento.getId()).orElseThrow().getStatus())
                    .isEqualTo(statusEsperadoEvento);

            for (ApostadorFixture f : fixtures) {
                Long apostadorId = f.apostador().getId();
                Apostador ap = apostadorRepository.findById(apostadorId).orElseThrow();
                List<Aposta> apostasDoApostador = apostaRepository.findAll().stream()
                        .filter(a -> a.getApostador() != null && apostadorId.equals(a.getApostador().getId()))
                        .toList();
                List<Transacao> txs = transacaoRepository.buscarExtrato(
                        apostadorId, null, null, null, Pageable.unpaged()).getContent();

                if (apostasDoApostador.isEmpty()) {
                    assertThat(ap.getSaldo()).isEqualByComparingTo("100.00");
                    assertThat(txs).isEmpty();
                } else {
                    assertThat(apostasDoApostador).hasSize(1);
                    Aposta bet = apostasDoApostador.get(0);
                    if (testarEncerramento) {
                        assertThat(bet.getStatus()).isEqualTo(StatusAposta.GANHA);
                        assertThat(ap.getSaldo()).isEqualByComparingTo("130.00"); // 100 - 20 + 50
                        assertThat(txs).hasSize(2);
                    } else {
                        assertThat(bet.getStatus()).isEqualTo(StatusAposta.ANULADA);
                        assertThat(ap.getSaldo()).isEqualByComparingTo("100.00"); // 100 - 20 + 20
                        assertThat(txs).hasSize(2);
                    }
                }
            }
        }
    }

    @Test
    void deveLiquidarECancelarCemApostasEmUnicaTransacaoComTotaisExatos() throws Exception {
        Evento eventoEnc = criarEventoNoBanco(StatusEvento.ABERTO, LocalDateTime.now().plusDays(2));
        OpcaoAposta opWin = criarOpcaoNoBanco(eventoEnc, "Win", new BigDecimal("1.55"));
        OpcaoAposta opLose = criarOpcaoNoBanco(eventoEnc, "Lose", new BigDecimal("2.50"));

        Evento eventoCanc = criarEventoNoBanco(StatusEvento.ABERTO, LocalDateTime.now().plusDays(3));
        OpcaoAposta opCanc = criarOpcaoNoBanco(eventoCanc, "Op", new BigDecimal("2.00"));

        ApostadorFixture apostadorEnc = criarApostadorComUsuario("bulk100_enc", new BigDecimal("2000.00"));
        ApostadorFixture apostadorCanc = criarApostadorComUsuario("bulk100_canc", new BigDecimal("2000.00"));

        BigDecimal esperadoTotalPago = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        for (int i = 0; i < 100; i++) {
            boolean ganha = (i < 60);
            BigDecimal valor = new BigDecimal("1.01").add(new BigDecimal(i).multiply(new BigDecimal("0.05")));
            OpcaoAposta op = ganha ? opWin : opLose;
            salvarApostaNoBanco(apostadorEnc.apostador(), op, valor, op.getOdd(), null, StatusAposta.PENDENTE);
            if (ganha) {
                esperadoTotalPago = esperadoTotalPago.add(
                        valor.multiply(op.getOdd()).setScale(2, RoundingMode.HALF_UP));
            }
        }

        BigDecimal esperadoTotalEstornado = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        for (int i = 0; i < 100; i++) {
            BigDecimal valor = new BigDecimal("2.00").add(new BigDecimal(i).multiply(new BigDecimal("0.10")));
            salvarApostaNoBanco(apostadorCanc.apostador(), opCanc, valor, opCanc.getOdd(), null, StatusAposta.PENDENTE);
            esperadoTotalEstornado = esperadoTotalEstornado.add(valor);
        }

        SessaoAutenticada sessaoAdmin = autenticar("admin", "admin123");

        MvcResult encResult = mockMvc.perform(comAutenticacaoECsrf(
                        post("/api/eventos/{id}/encerramento", eventoEnc.getId()), sessaoAdmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new EncerramentoEventoRequestDTO(opWin.getId()))))
                .andExpect(status().isOk())
                .andReturn();

        LiquidacaoResumoResponseDTO resumoEnc = objectMapper.readValue(
                encResult.getResponse().getContentAsString(), LiquidacaoResumoResponseDTO.class);
        assertThat(resumoEnc.ganhas()).isEqualTo(60L);
        assertThat(resumoEnc.perdidas()).isEqualTo(40L);
        assertThat(resumoEnc.totalPago()).isEqualByComparingTo(esperadoTotalPago);
        assertThat(apostaRepository.buscarPorEventoEStatus(eventoEnc.getId(), StatusAposta.PENDENTE)).isEmpty();
        assertThat(apostadorRepository.findById(apostadorEnc.apostador().getId()).orElseThrow().getSaldo())
                .isEqualByComparingTo(new BigDecimal("2000.00").add(esperadoTotalPago));

        MvcResult cancResult = mockMvc.perform(comAutenticacaoECsrf(
                        post("/api/eventos/{id}/cancelamento", eventoCanc.getId()), sessaoAdmin))
                .andExpect(status().isOk())
                .andReturn();

        CancelamentoResumoResponseDTO resumoCanc = objectMapper.readValue(
                cancResult.getResponse().getContentAsString(), CancelamentoResumoResponseDTO.class);
        assertThat(resumoCanc.anuladas()).isEqualTo(100L);
        assertThat(resumoCanc.totalEstornado()).isEqualByComparingTo(esperadoTotalEstornado);
        assertThat(apostaRepository.buscarPorEventoEStatus(eventoCanc.getId(), StatusAposta.PENDENTE)).isEmpty();
        assertThat(apostadorRepository.findById(apostadorCanc.apostador().getId()).orElseThrow().getSaldo())
                .isEqualByComparingTo(new BigDecimal("2000.00").add(esperadoTotalEstornado));
    }

    @Test
    void deveBloquearExclusaoDeEventoEOpcaoCom409QuandoHouverApostaVinculada() throws Exception {
        ApostadorFixture fixture = criarApostadorComUsuario("del_ev_op", new BigDecimal("100.00"));
        Evento evento = criarEventoNoBanco(StatusEvento.ABERTO, LocalDateTime.now().plusDays(2));
        OpcaoAposta opcao = criarOpcaoNoBanco(evento, "Vitória", new BigDecimal("2.00"));
        SessaoAutenticada sessaoUser = autenticar(fixture.email(), "aposta123");

        apostarViaApi(sessaoUser, opcao.getId(), new BigDecimal("15.00"));

        SessaoAutenticada sessaoAdmin = autenticar("admin", "admin123");

        mockMvc.perform(comAutenticacaoECsrf(delete("/api/opcoes/{id}", opcao.getId()), sessaoAdmin))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status", is(409)));

        mockMvc.perform(comAutenticacaoECsrf(delete("/api/eventos/{id}", evento.getId()), sessaoAdmin))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status", is(409)));

        assertThat(eventoRepository.findById(evento.getId())).isPresent();
        assertThat(opcaoApostaRepository.findById(opcao.getId())).isPresent();
    }

    private static Stream<Arguments> casosArredondamentoHalfUp() {
        return Stream.of(
                Arguments.of("1.01", "1.05", "1.06"),
                Arguments.of("1.05", "1.05", "1.10"),
                Arguments.of("1.15", "1.05", "1.21"),
                Arguments.of("1.01", "1.55", "1.57"),
                Arguments.of("1.00", "1.05", "1.05"),
                Arguments.of("3.33", "1.50", "5.00"),
                Arguments.of("1.05", "1.10", "1.16"),
                Arguments.of("1.05", "1.30", "1.37"),
                Arguments.of("1.05", "1.70", "1.79"),
                Arguments.of("2.50", "1.05", "2.63")
        );
    }

    private ApostaResponseDTO apostarViaApi(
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

    private Aposta salvarApostaNoBanco(
            Apostador apostador,
            OpcaoAposta opcaoAposta,
            BigDecimal valor,
            BigDecimal oddRegistrada,
            BigDecimal premio,
            StatusAposta status) {
        Aposta salva = apostaRepository.save(new Aposta(
                apostador,
                opcaoAposta,
                valor,
                oddRegistrada,
                premio,
                status,
                LocalDateTime.now()));
        apostasCriadas.add(salva.getId());
        return salva;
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
