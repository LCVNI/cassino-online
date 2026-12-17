package com.uneb.lp3.cassino.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.uneb.lp3.cassino.dto.ApostaRequestDTO;
import com.uneb.lp3.cassino.dto.ApostaResponseDTO;
import com.uneb.lp3.cassino.dto.AuthUserResponseDTO;
import com.uneb.lp3.cassino.dto.CancelamentoResumoResponseDTO;
import com.uneb.lp3.cassino.dto.CsrfResponseDTO;
import com.uneb.lp3.cassino.dto.EncerramentoEventoRequestDTO;
import com.uneb.lp3.cassino.dto.LiquidacaoResumoResponseDTO;
import com.uneb.lp3.cassino.dto.PageDTO;
import com.uneb.lp3.cassino.dto.RankingItemResponseDTO;
import com.uneb.lp3.cassino.enums.Role;
import com.uneb.lp3.cassino.enums.StatusAposta;
import com.uneb.lp3.cassino.enums.StatusEvento;
import com.uneb.lp3.cassino.enums.TipoTransacao;
import com.uneb.lp3.cassino.model.Aposta;
import com.uneb.lp3.cassino.model.ApostaSelecao;
import com.uneb.lp3.cassino.model.Apostador;
import com.uneb.lp3.cassino.model.AppUser;
import com.uneb.lp3.cassino.model.Evento;
import com.uneb.lp3.cassino.model.OpcaoAposta;
import com.uneb.lp3.cassino.model.Transacao;
import com.uneb.lp3.cassino.repository.ApostaRepository;
import com.uneb.lp3.cassino.repository.ApostaSelecaoRepository;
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
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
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
class ApostaMultiplaConcurrencyRegressionTest {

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
    private ApostaSelecaoRepository apostaSelecaoRepository;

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
    void deveLiquidarMultiplaComoGanhaComUnicoPremioEmEncerramentosConcorrentesDeDoisEventos() throws Exception {
        for (int iter = 0; iter < 5; iter++) {
            ApostadorFixture fixture = criarApostadorComUsuario("mult_conc_win_" + iter, new BigDecimal("100.00"));
            Evento ev1 = criarEventoNoBanco("Jogo W1", StatusEvento.ABERTO, LocalDateTime.now().plusDays(2));
            Evento ev2 = criarEventoNoBanco("Jogo W2", StatusEvento.ABERTO, LocalDateTime.now().plusDays(3));
            OpcaoAposta op1Win = criarOpcaoNoBanco(ev1, "Casa 1", new BigDecimal("2.15"));
            OpcaoAposta op2Win = criarOpcaoNoBanco(ev2, "Casa 2", new BigDecimal("1.85"));
            // 2.15 * 1.85 = 3.9775 -> HALF_UP = 3.98; 20.00 * 3.98 = 79.60

            SessaoAutenticada sessaoUser = autenticar(fixture.email(), "aposta123");
            ApostaResponseDTO criada = registrarMultiplaViaApi(
                    sessaoUser, List.of(op1Win.getId(), op2Win.getId()), new BigDecimal("20.00"));
            assertThat(criada.oddRegistrada()).isEqualByComparingTo("3.98");

            SessaoAutenticada admin1 = autenticar("admin", "admin123");
            SessaoAutenticada admin2 = autenticar("admin", "admin123");

            CountDownLatch prontas = new CountDownLatch(2);
            CountDownLatch largada = new CountDownLatch(1);
            ExecutorService pool = Executors.newFixedThreadPool(2);

            try {
                Future<LiquidacaoResultado> f1 = pool.submit(() -> {
                    prontas.countDown();
                    assertThat(largada.await(5, TimeUnit.SECONDS)).isTrue();
                    return executarEncerramento(admin1, ev1.getId(), op1Win.getId());
                });
                Future<LiquidacaoResultado> f2 = pool.submit(() -> {
                    prontas.countDown();
                    assertThat(largada.await(5, TimeUnit.SECONDS)).isTrue();
                    return executarEncerramento(admin2, ev2.getId(), op2Win.getId());
                });

                assertThat(prontas.await(5, TimeUnit.SECONDS)).isTrue();
                largada.countDown();

                LiquidacaoResultado r1 = f1.get(15, TimeUnit.SECONDS);
                LiquidacaoResultado r2 = f2.get(15, TimeUnit.SECONDS);

                assertThat(r1.status()).isEqualTo(200);
                assertThat(r2.status()).isEqualTo(200);
                assertThat(r1.resumo().ganhas() + r2.resumo().ganhas()).isEqualTo(1L);
                assertThat(r1.resumo().perdidas() + r2.resumo().perdidas()).isZero();
                assertThat(r1.resumo().totalPago().add(r2.resumo().totalPago())).isEqualByComparingTo("79.60");
            } finally {
                pool.shutdownNow();
            }

            Aposta finalAposta = apostaRepository.findById(criada.id()).orElseThrow();
            assertThat(finalAposta.getStatus()).isEqualTo(StatusAposta.GANHA);
            assertThat(finalAposta.getPremio()).isEqualByComparingTo("79.60");

            List<ApostaSelecao> selecoes = apostaSelecaoRepository.buscarPorApostaIdsComDetalhes(List.of(criada.id()));
            assertThat(selecoes).hasSize(2)
                    .allSatisfy(s -> assertThat(s.getStatus()).isEqualTo(StatusAposta.GANHA));

            Apostador atualizado = apostadorRepository.findById(fixture.apostador().getId()).orElseThrow();
            assertThat(atualizado.getSaldo()).isEqualByComparingTo("159.60"); // 100 - 20 + 79.60

            List<Transacao> premios = transacaoRepository.buscarExtrato(
                    fixture.apostador().getId(), TipoTransacao.PREMIO, null, null, Pageable.unpaged()).getContent();
            assertThat(premios).hasSize(1);
            assertThat(premios.get(0).getValor()).isEqualByComparingTo("79.60");
        }
    }

    @Test
    void deveLiquidarMultiplaComoPerdidaSemPagamentoEmEncerramentosConcorrentesComUmaDerrota() throws Exception {
        for (int iter = 0; iter < 5; iter++) {
            ApostadorFixture fixture = criarApostadorComUsuario("mult_conc_loss_" + iter, new BigDecimal("100.00"));
            Evento ev1 = criarEventoNoBanco("Jogo L1", StatusEvento.ABERTO, LocalDateTime.now().plusDays(2));
            Evento ev2 = criarEventoNoBanco("Jogo L2", StatusEvento.ABERTO, LocalDateTime.now().plusDays(3));
            OpcaoAposta op1Apostada = criarOpcaoNoBanco(ev1, "Casa 1", new BigDecimal("2.00"));
            OpcaoAposta op1Vencedora = criarOpcaoNoBanco(ev1, "Visitante 1", new BigDecimal("2.50"));
            OpcaoAposta op2Apostada = criarOpcaoNoBanco(ev2, "Casa 2", new BigDecimal("3.00"));

            SessaoAutenticada sessaoUser = autenticar(fixture.email(), "aposta123");
            ApostaResponseDTO criada = registrarMultiplaViaApi(
                    sessaoUser, List.of(op1Apostada.getId(), op2Apostada.getId()), new BigDecimal("25.00"));

            SessaoAutenticada admin1 = autenticar("admin", "admin123");
            SessaoAutenticada admin2 = autenticar("admin", "admin123");

            CountDownLatch prontas = new CountDownLatch(2);
            CountDownLatch largada = new CountDownLatch(1);
            ExecutorService pool = Executors.newFixedThreadPool(2);

            try {
                Future<LiquidacaoResultado> f1 = pool.submit(() -> {
                    prontas.countDown();
                    assertThat(largada.await(5, TimeUnit.SECONDS)).isTrue();
                    return executarEncerramento(admin1, ev1.getId(), op1Vencedora.getId());
                });
                Future<LiquidacaoResultado> f2 = pool.submit(() -> {
                    prontas.countDown();
                    assertThat(largada.await(5, TimeUnit.SECONDS)).isTrue();
                    return executarEncerramento(admin2, ev2.getId(), op2Apostada.getId());
                });

                assertThat(prontas.await(5, TimeUnit.SECONDS)).isTrue();
                largada.countDown();

                LiquidacaoResultado r1 = f1.get(15, TimeUnit.SECONDS);
                LiquidacaoResultado r2 = f2.get(15, TimeUnit.SECONDS);

                assertThat(r1.status()).isEqualTo(200);
                assertThat(r2.status()).isEqualTo(200);
                assertThat(r1.resumo().ganhas() + r2.resumo().ganhas()).isZero();
                assertThat(r1.resumo().perdidas() + r2.resumo().perdidas()).isEqualTo(1L);
                assertThat(r1.resumo().totalPago().add(r2.resumo().totalPago())).isEqualByComparingTo("0.00");
            } finally {
                pool.shutdownNow();
            }

            Aposta finalAposta = apostaRepository.findById(criada.id()).orElseThrow();
            assertThat(finalAposta.getStatus()).isEqualTo(StatusAposta.PERDIDA);
            assertThat(finalAposta.getPremio()).isNull();

            Apostador atualizado = apostadorRepository.findById(fixture.apostador().getId()).orElseThrow();
            assertThat(atualizado.getSaldo()).isEqualByComparingTo("75.00");

            List<Transacao> premios = transacaoRepository.buscarExtrato(
                    fixture.apostador().getId(), TipoTransacao.PREMIO, null, null, Pageable.unpaged()).getContent();
            assertThat(premios).isEmpty();
        }
    }

    @Test
    void deveLiquidarMultiplaComOddRecalculadaEUnicoPremioEmEncerramentoECancelamentoConcorrentes()
            throws Exception {
        for (int iter = 0; iter < 5; iter++) {
            ApostadorFixture fixture = criarApostadorComUsuario("mult_conc_wc_" + iter, new BigDecimal("100.00"));
            Evento ev1 = criarEventoNoBanco("Jogo WC1", StatusEvento.ABERTO, LocalDateTime.now().plusDays(2));
            Evento ev2 = criarEventoNoBanco("Jogo WC2", StatusEvento.ABERTO, LocalDateTime.now().plusDays(3));
            OpcaoAposta op1Win = criarOpcaoNoBanco(ev1, "Casa 1", new BigDecimal("2.50"));
            OpcaoAposta op2Canc = criarOpcaoNoBanco(ev2, "Casa 2", new BigDecimal("3.20"));

            SessaoAutenticada sessaoUser = autenticar(fixture.email(), "aposta123");
            ApostaResponseDTO criada = registrarMultiplaViaApi(
                    sessaoUser, List.of(op1Win.getId(), op2Canc.getId()), new BigDecimal("15.00"));
            // oddTotal inicial = 8.00; após cancelar ev2, odd recalculada = 2.50; premio = 37.50

            SessaoAutenticada adminEnc = autenticar("admin", "admin123");
            SessaoAutenticada adminCanc = autenticar("admin", "admin123");

            CountDownLatch prontas = new CountDownLatch(2);
            CountDownLatch largada = new CountDownLatch(1);
            ExecutorService pool = Executors.newFixedThreadPool(2);

            try {
                Future<LiquidacaoResultado> fEnc = pool.submit(() -> {
                    prontas.countDown();
                    assertThat(largada.await(5, TimeUnit.SECONDS)).isTrue();
                    return executarEncerramento(adminEnc, ev1.getId(), op1Win.getId());
                });
                Future<CancelamentoResultado> fCanc = pool.submit(() -> {
                    prontas.countDown();
                    assertThat(largada.await(5, TimeUnit.SECONDS)).isTrue();
                    return executarCancelamento(adminCanc, ev2.getId());
                });

                assertThat(prontas.await(5, TimeUnit.SECONDS)).isTrue();
                largada.countDown();

                LiquidacaoResultado rEnc = fEnc.get(15, TimeUnit.SECONDS);
                CancelamentoResultado rCanc = fCanc.get(15, TimeUnit.SECONDS);

                assertThat(rEnc.status()).isEqualTo(200);
                assertThat(rCanc.status()).isEqualTo(200);
                assertThat(rCanc.resumo().anuladas()).isZero();
                assertThat(rCanc.resumo().totalEstornado()).isEqualByComparingTo("0.00");
            } finally {
                pool.shutdownNow();
            }

            Aposta finalAposta = apostaRepository.findById(criada.id()).orElseThrow();
            assertThat(finalAposta.getStatus()).isEqualTo(StatusAposta.GANHA);
            assertThat(finalAposta.getOddRegistrada()).isEqualByComparingTo("2.50");
            assertThat(finalAposta.getPremio()).isEqualByComparingTo("37.50");

            List<ApostaSelecao> selecoes = apostaSelecaoRepository.buscarPorApostaIdsComDetalhes(List.of(criada.id()));
            assertThat(selecoes).hasSize(2);
            assertThat(selecoes.get(0).getStatus()).isEqualTo(StatusAposta.GANHA);
            assertThat(selecoes.get(1).getStatus()).isEqualTo(StatusAposta.ANULADA);

            Apostador atualizado = apostadorRepository.findById(fixture.apostador().getId()).orElseThrow();
            assertThat(atualizado.getSaldo()).isEqualByComparingTo("122.50"); // 100 - 15 + 37.50

            List<Transacao> premios = transacaoRepository.buscarExtrato(
                    fixture.apostador().getId(), TipoTransacao.PREMIO, null, null, Pageable.unpaged()).getContent();
            assertThat(premios).hasSize(1);
            assertThat(premios.get(0).getValor()).isEqualByComparingTo("37.50");

            List<Transacao> estornos = transacaoRepository.buscarExtrato(
                    fixture.apostador().getId(), TipoTransacao.ESTORNO, null, null, Pageable.unpaged()).getContent();
            assertThat(estornos).isEmpty();
        }
    }

    @Test
    void deveAnularMultiplaComUnicoEstornoEmCancelamentosConcorrentesDeDoisEventos() throws Exception {
        for (int iter = 0; iter < 5; iter++) {
            ApostadorFixture fixture = criarApostadorComUsuario("mult_conc_cc_" + iter, new BigDecimal("100.00"));
            Evento ev1 = criarEventoNoBanco("Jogo CC1", StatusEvento.ABERTO, LocalDateTime.now().plusDays(2));
            Evento ev2 = criarEventoNoBanco("Jogo CC2", StatusEvento.ABERTO, LocalDateTime.now().plusDays(3));
            OpcaoAposta op1 = criarOpcaoNoBanco(ev1, "Casa 1", new BigDecimal("2.00"));
            OpcaoAposta op2 = criarOpcaoNoBanco(ev2, "Casa 2", new BigDecimal("3.00"));

            SessaoAutenticada sessaoUser = autenticar(fixture.email(), "aposta123");
            ApostaResponseDTO criada = registrarMultiplaViaApi(
                    sessaoUser, List.of(op1.getId(), op2.getId()), new BigDecimal("25.00"));

            SessaoAutenticada admin1 = autenticar("admin", "admin123");
            SessaoAutenticada admin2 = autenticar("admin", "admin123");

            CountDownLatch prontas = new CountDownLatch(2);
            CountDownLatch largada = new CountDownLatch(1);
            ExecutorService pool = Executors.newFixedThreadPool(2);

            try {
                Future<CancelamentoResultado> f1 = pool.submit(() -> {
                    prontas.countDown();
                    assertThat(largada.await(5, TimeUnit.SECONDS)).isTrue();
                    return executarCancelamento(admin1, ev1.getId());
                });
                Future<CancelamentoResultado> f2 = pool.submit(() -> {
                    prontas.countDown();
                    assertThat(largada.await(5, TimeUnit.SECONDS)).isTrue();
                    return executarCancelamento(admin2, ev2.getId());
                });

                assertThat(prontas.await(5, TimeUnit.SECONDS)).isTrue();
                largada.countDown();

                CancelamentoResultado r1 = f1.get(15, TimeUnit.SECONDS);
                CancelamentoResultado r2 = f2.get(15, TimeUnit.SECONDS);

                assertThat(r1.status()).isEqualTo(200);
                assertThat(r2.status()).isEqualTo(200);
                assertThat(r1.resumo().anuladas() + r2.resumo().anuladas()).isEqualTo(1L);
                assertThat(r1.resumo().totalEstornado().add(r2.resumo().totalEstornado()))
                        .isEqualByComparingTo("25.00");
            } finally {
                pool.shutdownNow();
            }

            Aposta finalAposta = apostaRepository.findById(criada.id()).orElseThrow();
            assertThat(finalAposta.getStatus()).isEqualTo(StatusAposta.ANULADA);
            assertThat(finalAposta.getPremio()).isNull();

            List<ApostaSelecao> selecoes = apostaSelecaoRepository.buscarPorApostaIdsComDetalhes(List.of(criada.id()));
            assertThat(selecoes).hasSize(2)
                    .allSatisfy(s -> assertThat(s.getStatus()).isEqualTo(StatusAposta.ANULADA));

            Apostador atualizado = apostadorRepository.findById(fixture.apostador().getId()).orElseThrow();
            assertThat(atualizado.getSaldo()).isEqualByComparingTo("100.00");

            List<Transacao> estornos = transacaoRepository.buscarExtrato(
                    fixture.apostador().getId(), TipoTransacao.ESTORNO, null, null, Pageable.unpaged()).getContent();
            assertThat(estornos).hasSize(1);
            assertThat(estornos.get(0).getValor()).isEqualByComparingTo("25.00");
        }
    }

    @Test
    void deveEvitarDeadlockEmEncerramentosConcorrentesComMultiplasEmOrdensOpostas() throws Exception {
        for (int iter = 0; iter < 3; iter++) {
            ApostadorFixture fA = criarApostadorComUsuario("mult_dl_A_" + iter, new BigDecimal("100.00"));
            ApostadorFixture fB = criarApostadorComUsuario("mult_dl_B_" + iter, new BigDecimal("100.00"));
            Evento ev1 = criarEventoNoBanco("Jogo DL1", StatusEvento.ABERTO, LocalDateTime.now().plusDays(2));
            Evento ev2 = criarEventoNoBanco("Jogo DL2", StatusEvento.ABERTO, LocalDateTime.now().plusDays(3));
            OpcaoAposta op1 = criarOpcaoNoBanco(ev1, "Casa 1", new BigDecimal("2.00"));
            OpcaoAposta op2 = criarOpcaoNoBanco(ev2, "Casa 2", new BigDecimal("2.50"));

            SessaoAutenticada sessaoA = autenticar(fA.email(), "aposta123");
            SessaoAutenticada sessaoB = autenticar(fB.email(), "aposta123");

            ApostaResponseDTO apostaA = registrarMultiplaViaApi(
                    sessaoA, List.of(op1.getId(), op2.getId()), new BigDecimal("10.00"));
            ApostaResponseDTO apostaB = registrarMultiplaViaApi(
                    sessaoB, List.of(op2.getId(), op1.getId()), new BigDecimal("20.00"));

            SessaoAutenticada admin1 = autenticar("admin", "admin123");
            SessaoAutenticada admin2 = autenticar("admin", "admin123");

            CountDownLatch prontas = new CountDownLatch(2);
            CountDownLatch largada = new CountDownLatch(1);
            ExecutorService pool = Executors.newFixedThreadPool(2);

            try {
                Future<LiquidacaoResultado> f1 = pool.submit(() -> {
                    prontas.countDown();
                    assertThat(largada.await(5, TimeUnit.SECONDS)).isTrue();
                    return executarEncerramento(admin1, ev1.getId(), op1.getId());
                });
                Future<LiquidacaoResultado> f2 = pool.submit(() -> {
                    prontas.countDown();
                    assertThat(largada.await(5, TimeUnit.SECONDS)).isTrue();
                    return executarEncerramento(admin2, ev2.getId(), op2.getId());
                });

                assertThat(prontas.await(5, TimeUnit.SECONDS)).isTrue();
                largada.countDown();

                assertThat(f1.get(15, TimeUnit.SECONDS).status()).isEqualTo(200);
                assertThat(f2.get(15, TimeUnit.SECONDS).status()).isEqualTo(200);
            } finally {
                pool.shutdownNow();
            }

            assertThat(apostaRepository.findById(apostaA.id()).orElseThrow().getStatus())
                    .isEqualTo(StatusAposta.GANHA);
            assertThat(apostaRepository.findById(apostaB.id()).orElseThrow().getStatus())
                    .isEqualTo(StatusAposta.GANHA);
            assertThat(apostadorRepository.findById(fA.apostador().getId()).orElseThrow().getSaldo())
                    .isEqualByComparingTo("140.00"); // 100 - 10 + 50
            assertThat(apostadorRepository.findById(fB.apostador().getId()).orElseThrow().getSaldo())
                    .isEqualByComparingTo("180.00"); // 100 - 20 + 100
        }
    }

    @Test
    void deveImpedirUltrapassagemDeLimiteDiarioEmApostasConcorrentesNoMesmoDia() throws Exception {
        for (int iter = 0; iter < 5; iter++) {
            ApostadorFixture fixture = criarApostadorComUsuario("lim_race_" + iter, new BigDecimal("500.00"));
            SessaoAutenticada sessaoUser = autenticar(fixture.email(), "aposta123");

            mockMvc.perform(comAutenticacaoECsrf(
                            put("/api/apostadores/{id}/limite-diario", fixture.apostador().getId()), sessaoUser)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"valor\": 100.00}"))
                    .andExpect(status().isOk());

            int threads = 6;
            List<OpcaoAposta> opcoes = new ArrayList<>();
            List<SessaoAutenticada> sessoes = new ArrayList<>();
            for (int t = 0; t < threads; t++) {
                // Eventos distintos para não serializar pelo lock pessimista do mesmo Evento
                Evento ev = criarEventoNoBanco("Race Lim " + t, StatusEvento.ABERTO, LocalDateTime.now().plusDays(2 + t));
                opcoes.add(criarOpcaoNoBanco(ev, "Vitória", new BigDecimal("2.00")));
                sessoes.add(autenticar(fixture.email(), "aposta123"));
            }

            CountDownLatch prontas = new CountDownLatch(threads);
            CountDownLatch largada = new CountDownLatch(1);
            ExecutorService pool = Executors.newFixedThreadPool(threads);
            List<Future<Integer>> futures = new ArrayList<>();

            try {
                for (int t = 0; t < threads; t++) {
                    SessaoAutenticada s = sessoes.get(t);
                    Long opcaoId = opcoes.get(t).getId();
                    futures.add(pool.submit(() -> {
                        prontas.countDown();
                        assertThat(largada.await(5, TimeUnit.SECONDS)).isTrue();
                        return mockMvc.perform(comAutenticacaoECsrf(post("/api/apostas"), s)
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(objectMapper.writeValueAsString(
                                                new ApostaRequestDTO(opcaoId, new BigDecimal("60.00")))))
                                .andReturn().getResponse().getStatus();
                    }));
                }

                assertThat(prontas.await(5, TimeUnit.SECONDS)).isTrue();
                largada.countDown();

                List<Integer> statuses = new ArrayList<>();
                for (Future<Integer> f : futures) {
                    int st = f.get(15, TimeUnit.SECONDS);
                    assertThat(st).isIn(201, 409);
                    statuses.add(st);
                }

                assertThat(statuses.stream().filter(s -> s == 201).count()).isEqualTo(1L);
                assertThat(statuses.stream().filter(s -> s == 409).count()).isEqualTo(threads - 1L);
            } finally {
                pool.shutdownNow();
            }

            LocalDate hoje = LocalDate.now();
            BigDecimal somaPersistidaHoje = apostaRepository.somarValorApostadoNoPeriodo(
                    fixture.apostador().getId(),
                    hoje.atStartOfDay(),
                    hoje.plusDays(1).atStartOfDay());
            assertThat(somaPersistidaHoje).isEqualByComparingTo("60.00");
            assertThat(somaPersistidaHoje).isLessThanOrEqualTo(new BigDecimal("100.00"));
            assertThat(apostadorRepository.findById(fixture.apostador().getId()).orElseThrow().getSaldo())
                    .isEqualByComparingTo("440.00");
        }
    }

    @Test
    void deveLiquidarMultiplaDeTresSelecoesComCancelamentoParcialEPosteriorVitoria() throws Exception {
        ApostadorFixture fixture = criarApostadorComUsuario("mult_3legs", new BigDecimal("100.00"));
        Evento ev1 = criarEventoNoBanco("Perna 1", StatusEvento.ABERTO, LocalDateTime.now().plusDays(2));
        Evento ev2 = criarEventoNoBanco("Perna 2", StatusEvento.ABERTO, LocalDateTime.now().plusDays(3));
        Evento ev3 = criarEventoNoBanco("Perna 3", StatusEvento.ABERTO, LocalDateTime.now().plusDays(4));

        OpcaoAposta op1 = criarOpcaoNoBanco(ev1, "Casa 1", new BigDecimal("2.00"));
        OpcaoAposta op2 = criarOpcaoNoBanco(ev2, "Casa 2", new BigDecimal("3.00"));
        OpcaoAposta op3 = criarOpcaoNoBanco(ev3, "Casa 3", new BigDecimal("1.55"));
        // Odd inicial: 2.00 * 3.00 * 1.55 = 9.30

        SessaoAutenticada sessaoUser = autenticar(fixture.email(), "aposta123");
        SessaoAutenticada sessaoAdmin = autenticar("admin", "admin123");

        // Rejeita lista com opção duplicada em 3 seleções [op1, op2, op1] -> 409
        mockMvc.perform(comAutenticacaoECsrf(post("/api/apostas"), sessaoUser)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(ApostaRequestDTO.multipla(
                                List.of(op1.getId(), op2.getId(), op1.getId()), new BigDecimal("10.00")))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status", is(409)))
                .andExpect(jsonPath("$.mensagem", is("Não é possível selecionar mais de uma opção do mesmo evento")));

        ApostaResponseDTO criada = registrarMultiplaViaApi(
                sessaoUser, List.of(op1.getId(), op2.getId(), op3.getId()), new BigDecimal("10.00"));
        assertThat(criada.oddRegistrada()).isEqualByComparingTo("9.30");
        assertThat(criada.retornoPotencial()).isEqualByComparingTo("93.00");

        // 1) Evento 1 vence -> permanece PENDENTE
        mockMvc.perform(comAutenticacaoECsrf(post("/api/eventos/{id}/encerramento", ev1.getId()), sessaoAdmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new EncerramentoEventoRequestDTO(op1.getId()))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ganhas", is(0)));

        // 2) Evento 2 é cancelado -> permanece PENDENTE com odd recalculada 2.00 * 1.55 = 3.10
        mockMvc.perform(comAutenticacaoECsrf(post("/api/eventos/{id}/cancelamento", ev2.getId()), sessaoAdmin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.anuladas", is(0)));

        ApostaResponseDTO aposCancelamento = consultarUnicaAposta(sessaoUser);
        assertThat(aposCancelamento.status()).isEqualTo(StatusAposta.PENDENTE);
        assertThat(aposCancelamento.oddRegistrada()).isEqualByComparingTo("3.10");
        assertThat(aposCancelamento.retornoPotencial()).isEqualByComparingTo("31.00");
        assertThat(aposCancelamento.selecoes().get(0).status()).isEqualTo(StatusAposta.GANHA);
        assertThat(aposCancelamento.selecoes().get(1).status()).isEqualTo(StatusAposta.ANULADA);
        assertThat(aposCancelamento.selecoes().get(2).status()).isEqualTo(StatusAposta.PENDENTE);

        // 3) Evento 3 vence -> liquida GANHA pagando 31.00
        mockMvc.perform(comAutenticacaoECsrf(post("/api/eventos/{id}/encerramento", ev3.getId()), sessaoAdmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new EncerramentoEventoRequestDTO(op3.getId()))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ganhas", is(1)))
                .andExpect(jsonPath("$.totalPago", is(31.0)));

        ApostaResponseDTO finalDto = consultarUnicaAposta(sessaoUser);
        assertThat(finalDto.status()).isEqualTo(StatusAposta.GANHA);
        assertThat(finalDto.premio()).isEqualByComparingTo("31.00");
        assertThat(apostadorRepository.findById(fixture.apostador().getId()).orElseThrow().getSaldo())
                .isEqualByComparingTo("121.00"); // 100 - 10 + 31

        List<Transacao> premios = transacaoRepository.buscarExtrato(
                fixture.apostador().getId(), TipoTransacao.PREMIO, null, null, Pageable.unpaged()).getContent();
        assertThat(premios).hasSize(1);
        assertThat(premios.get(0).getValor()).isEqualByComparingTo("31.00");
    }

    @Test
    void deveManterContagemCorretaDePaginacaoEmHistoricoComMultiplasDeTresSelecoesEStatusVazio() throws Exception {
        ApostadorFixture fixture = criarApostadorComUsuario("hist_pag_3legs", new BigDecimal("200.00"));
        Evento ev1 = criarEventoNoBanco("H1", StatusEvento.ABERTO, LocalDateTime.now().plusDays(2));
        Evento ev2 = criarEventoNoBanco("H2", StatusEvento.ABERTO, LocalDateTime.now().plusDays(3));
        Evento ev3 = criarEventoNoBanco("H3", StatusEvento.ABERTO, LocalDateTime.now().plusDays(4));
        OpcaoAposta op1 = criarOpcaoNoBanco(ev1, "O1", new BigDecimal("2.00"));
        OpcaoAposta op2 = criarOpcaoNoBanco(ev2, "O2", new BigDecimal("2.00"));
        OpcaoAposta op3 = criarOpcaoNoBanco(ev3, "O3", new BigDecimal("2.00"));

        SessaoAutenticada sessaoUser = autenticar(fixture.email(), "aposta123");
        for (int i = 0; i < 3; i++) {
            registrarMultiplaViaApi(sessaoUser, List.of(op1.getId(), op2.getId(), op3.getId()), new BigDecimal("10.00"));
        }

        // totalElements deve ser 3 (apostas), nunca 9 (seleções), e ?status= vazio retorna todas
        MvcResult result = mockMvc.perform(get("/api/apostas")
                        .session(sessaoUser.session())
                        .param("status", "")
                        .param("page", "0")
                        .param("size", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements", is(3)))
                .andExpect(jsonPath("$.totalPages", is(2)))
                .andReturn();

        PageDTO<ApostaResponseDTO> pagina = objectMapper.readValue(
                result.getResponse().getContentAsString(),
                new TypeReference<PageDTO<ApostaResponseDTO>>() {});
        assertThat(pagina.content()).hasSize(2);
        assertThat(pagina.content()).allSatisfy(a -> assertThat(a.selecoes()).hasSize(3));
    }

    @Test
    void deveRespeitarLimitesExatosDeDiaUnicoAbertoELucroNegativoNoRanking() throws Exception {
        Evento evento = criarEventoNoBanco("Ranking Boundary", StatusEvento.ENCERRADO, LocalDateTime.of(2025, 3, 15, 10, 0));
        OpcaoAposta opcao = criarOpcaoNoBanco(evento, "Vitória", new BigDecimal("2.00"));

        ApostadorFixture f = criarApostadorComUsuario("rank_bound", BigDecimal.ZERO.setScale(2));

        // Dentro de 2025-03-15 (inclusive nas extremidades)
        salvarAposta(f.apostador(), opcao, "10.00", "2.00", "20.00", StatusAposta.GANHA,
                LocalDateTime.of(2025, 3, 15, 0, 0, 0));
        salvarAposta(f.apostador(), opcao, "50.00", "2.00", null, StatusAposta.PERDIDA,
                LocalDateTime.of(2025, 3, 15, 23, 59, 59, 999_000_000));
        // Fora de 2025-03-15
        salvarAposta(f.apostador(), opcao, "100.00", "2.00", "200.00", StatusAposta.GANHA,
                LocalDateTime.of(2025, 3, 14, 23, 59, 59, 999_000_000));
        salvarAposta(f.apostador(), opcao, "100.00", "2.00", "200.00", StatusAposta.GANHA,
                LocalDateTime.of(2025, 3, 16, 0, 0, 0));

        SessaoAutenticada sessaoUser = autenticar(f.email(), "aposta123");

        // Dia único exato [2025-03-15, 2025-03-15] -> lucro = 20 - 60 = -40.00
        MvcResult singleDay = mockMvc.perform(get("/api/ranking")
                        .session(sessaoUser.session())
                        .param("inicio", "2025-03-15")
                        .param("fim", "2025-03-15"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements", is(1)))
                .andReturn();

        PageDTO<RankingItemResponseDTO> pageSingle = objectMapper.readValue(
                singleDay.getResponse().getContentAsString(),
                new TypeReference<PageDTO<RankingItemResponseDTO>>() {});
        RankingItemResponseDTO item = pageSingle.content().get(0);
        assertThat(item.totalApostado()).isEqualByComparingTo("60.00");
        assertThat(item.totalPremios()).isEqualByComparingTo("20.00");
        assertThat(item.lucro()).isEqualByComparingTo("-40.00");
        assertThat(item.quantidadeApostas()).isEqualTo(2L);

        // Zero resultados
        mockMvc.perform(get("/api/ranking")
                        .session(sessaoUser.session())
                        .param("inicio", "2020-01-01")
                        .param("fim", "2020-01-31"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", empty()))
                .andExpect(jsonPath("$.totalElements", is(0)))
                .andExpect(jsonPath("$.totalPages", is(0)));

        // Apenas inicio (fim == null) e apenas fim (inicio == null)
        mockMvc.perform(get("/api/ranking")
                        .session(sessaoUser.session())
                        .param("inicio", "2025-03-15"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[?(@.apostadorId == " + f.apostador().getId() + ")].totalApostado")
                        .value(org.hamcrest.Matchers.hasItem(160.0)));

        mockMvc.perform(get("/api/ranking")
                        .session(sessaoUser.session())
                        .param("fim", "2025-03-15"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[?(@.apostadorId == " + f.apostador().getId() + ")].totalApostado")
                        .value(org.hamcrest.Matchers.hasItem(160.0)));
    }

    @Test
    void deveImpedirSelecaoOrfaEmCorridaEntreApostaMultiplaEEncerramentoDeEvento() throws Exception {
        for (int iter = 0; iter < 5; iter++) {
            ApostadorFixture fixture = criarApostadorComUsuario("mult_race_enc_" + iter, new BigDecimal("200.00"));
            Evento ev1 = criarEventoNoBanco("Race E1", StatusEvento.ABERTO, LocalDateTime.now().plusDays(2));
            Evento ev2 = criarEventoNoBanco("Race E2", StatusEvento.ABERTO, LocalDateTime.now().plusDays(3));
            OpcaoAposta op1 = criarOpcaoNoBanco(ev1, "Casa 1", new BigDecimal("2.00"));
            OpcaoAposta op2 = criarOpcaoNoBanco(ev2, "Casa 2", new BigDecimal("2.50"));

            SessaoAutenticada sessaoUser = autenticar(fixture.email(), "aposta123");
            SessaoAutenticada sessaoAdmin = autenticar("admin", "admin123");

            CountDownLatch prontas = new CountDownLatch(2);
            CountDownLatch largada = new CountDownLatch(1);
            ExecutorService pool = Executors.newFixedThreadPool(2);

            try {
                Future<Integer> fBet = pool.submit(() -> {
                    prontas.countDown();
                    assertThat(largada.await(5, TimeUnit.SECONDS)).isTrue();
                    return mockMvc.perform(comAutenticacaoECsrf(post("/api/apostas"), sessaoUser)
                                    .contentType(MediaType.APPLICATION_JSON)
                                    .content(objectMapper.writeValueAsString(ApostaRequestDTO.multipla(
                                            List.of(op1.getId(), op2.getId()), new BigDecimal("20.00")))))
                            .andReturn().getResponse().getStatus();
                });
                Future<LiquidacaoResultado> fEnc = pool.submit(() -> {
                    prontas.countDown();
                    assertThat(largada.await(5, TimeUnit.SECONDS)).isTrue();
                    return executarEncerramento(sessaoAdmin, ev1.getId(), op1.getId());
                });

                assertThat(prontas.await(5, TimeUnit.SECONDS)).isTrue();
                largada.countDown();

                int statusBet = fBet.get(15, TimeUnit.SECONDS);
                LiquidacaoResultado resEnc = fEnc.get(15, TimeUnit.SECONDS);
                assertThat(statusBet).isIn(201, 409);
                assertThat(resEnc.status()).isEqualTo(200);
            } finally {
                pool.shutdownNow();
            }

            // Nunca pode restar seleção PENDENTE em evento já ENCERRADO
            assertThat(apostaSelecaoRepository.buscarPorEventoEStatus(ev1.getId(), StatusAposta.PENDENTE)).isEmpty();
        }
    }

    @Test
    void deveTratarLimitesDeEntradaDeLimiteDiarioEStatusEmBrancoComEspacos() throws Exception {
        ApostadorFixture fixture = criarApostadorComUsuario("bound_extra", new BigDecimal("200.00"));
        SessaoAutenticada sessaoUser = autenticar(fixture.email(), "aposta123");

        // status com espaços em branco (?status=   ) -> Spring trata como nulo/branco ou 400?
        // Em Spring WebDataBinder, StringTrimmerEditor não é registrado por padrão, mas StringToEnumConverter retorna null para empty/blank?
        // Vamos verificar comportamento real:
        mockMvc.perform(get("/api/apostas")
                        .session(sessaoUser.session())
                        .param("status", ""))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements", is(0)));

        // Limite diário máximo permitido (10 dígitos inteiros, 2 decimais) -> 200
        mockMvc.perform(comAutenticacaoECsrf(
                        put("/api/apostadores/{id}/limite-diario", fixture.apostador().getId()), sessaoUser)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"valor\": 9999999999.99}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.limiteDiario", is(9999999999.99)));

        // Limite diário acima de 10 dígitos inteiros -> 400
        mockMvc.perform(comAutenticacaoECsrf(
                        put("/api/apostadores/{id}/limite-diario", fixture.apostador().getId()), sessaoUser)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"valor\": 10000000000.00}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)));

        // Corpo {} (valor ausente -> null) também remove o limite
        mockMvc.perform(comAutenticacaoECsrf(
                        put("/api/apostadores/{id}/limite-diario", fixture.apostador().getId()), sessaoUser)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.limiteDiario").doesNotExist());
    }

    private LiquidacaoResultado executarEncerramento(
            SessaoAutenticada sessaoAdmin,
            Long eventoId,
            Long opcaoVencedoraId) throws Exception {
        MvcResult result = mockMvc.perform(comAutenticacaoECsrf(
                        post("/api/eventos/{id}/encerramento", eventoId), sessaoAdmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new EncerramentoEventoRequestDTO(opcaoVencedoraId))))
                .andReturn();
        int status = result.getResponse().getStatus();
        LiquidacaoResumoResponseDTO resumo = status == 200
                ? objectMapper.readValue(result.getResponse().getContentAsString(), LiquidacaoResumoResponseDTO.class)
                : null;
        return new LiquidacaoResultado(status, resumo);
    }

    private CancelamentoResultado executarCancelamento(
            SessaoAutenticada sessaoAdmin,
            Long eventoId) throws Exception {
        MvcResult result = mockMvc.perform(comAutenticacaoECsrf(
                        post("/api/eventos/{id}/cancelamento", eventoId), sessaoAdmin))
                .andReturn();
        int status = result.getResponse().getStatus();
        CancelamentoResumoResponseDTO resumo = status == 200
                ? objectMapper.readValue(result.getResponse().getContentAsString(), CancelamentoResumoResponseDTO.class)
                : null;
        return new CancelamentoResultado(status, resumo);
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

    private ApostaResponseDTO consultarUnicaAposta(SessaoAutenticada sessaoUser) throws Exception {
        MvcResult result = mockMvc.perform(get("/api/apostas").session(sessaoUser.session()))
                .andExpect(status().isOk())
                .andReturn();
        PageDTO<ApostaResponseDTO> pagina = objectMapper.readValue(
                result.getResponse().getContentAsString(),
                new TypeReference<PageDTO<ApostaResponseDTO>>() {});
        assertThat(pagina.content()).hasSize(1);
        return pagina.content().get(0);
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
        Cookie cookie = result.getResponse().getCookie("XSRF-TOKEN");
        MockHttpSession sessionObtida = (MockHttpSession) result.getRequest().getSession(false);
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

    private record LiquidacaoResultado(int status, LiquidacaoResumoResponseDTO resumo) {
    }

    private record CancelamentoResultado(int status, CancelamentoResumoResponseDTO resumo) {
    }
}
