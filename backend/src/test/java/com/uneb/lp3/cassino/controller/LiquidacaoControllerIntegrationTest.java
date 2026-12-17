package com.uneb.lp3.cassino.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.reset;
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
import com.uneb.lp3.cassino.service.CarteiraService;
import jakarta.servlet.http.Cookie;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.data.domain.Pageable;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest
@AutoConfigureMockMvc
class LiquidacaoControllerIntegrationTest {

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

    @MockitoSpyBean
    private CarteiraService carteiraService;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private final List<Long> apostasCriadas = new ArrayList<>();
    private final List<Long> apostadoresCriados = new ArrayList<>();
    private final List<Long> opcoesCriadas = new ArrayList<>();
    private final List<Long> eventosCriados = new ArrayList<>();

    @AfterEach
    void limparFixtures() {
        reset(carteiraService);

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
    void deveRetornar401SemAutenticacaoE403SemCsrfOuComPerfilUser() throws Exception {
        Evento evento = criarEventoNoBanco(StatusEvento.ABERTO, LocalDateTime.now().plusDays(2));
        OpcaoAposta opcao = criarOpcaoNoBanco(evento, "Vitória Casa", new BigDecimal("2.10"));
        String encerramentoBody = """
                { "opcaoVencedoraId": %d }
                """.formatted(opcao.getId());

        CsrfState csrfAnonimo = obterCsrf(null);
        mockMvc.perform(post("/api/eventos/{id}/encerramento", evento.getId())
                        .cookie(csrfAnonimo.cookie())
                        .header(csrfAnonimo.headerName(), csrfAnonimo.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(encerramentoBody))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status", is(401)))
                .andExpect(jsonPath("$.mensagem", is("Autenticação necessária")))
                .andExpect(jsonPath("$.campos", empty()));

        mockMvc.perform(post("/api/eventos/{id}/cancelamento", evento.getId())
                        .cookie(csrfAnonimo.cookie())
                        .header(csrfAnonimo.headerName(), csrfAnonimo.token()))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status", is(401)))
                .andExpect(jsonPath("$.mensagem", is("Autenticação necessária")))
                .andExpect(jsonPath("$.campos", empty()));

        SessaoAutenticada sessaoAdmin = autenticar("admin", "admin123");
        mockMvc.perform(post("/api/eventos/{id}/encerramento", evento.getId())
                        .session(sessaoAdmin.session())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(encerramentoBody))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status", is(403)))
                .andExpect(jsonPath("$.mensagem", is("Acesso negado")));

        mockMvc.perform(post("/api/eventos/{id}/cancelamento", evento.getId())
                        .session(sessaoAdmin.session()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status", is(403)))
                .andExpect(jsonPath("$.mensagem", is("Acesso negado")));

        ApostadorFixture user = criarApostadorComUsuario("secuser", new BigDecimal("50.00"));
        SessaoAutenticada sessaoUser = autenticar(user.email(), "aposta123");
        mockMvc.perform(comAutenticacaoECsrf(post("/api/eventos/{id}/encerramento", evento.getId()), sessaoUser)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(encerramentoBody))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status", is(403)))
                .andExpect(jsonPath("$.mensagem", is("Acesso negado")));

        mockMvc.perform(comAutenticacaoECsrf(post("/api/eventos/{id}/cancelamento", evento.getId()), sessaoUser))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status", is(403)))
                .andExpect(jsonPath("$.mensagem", is("Acesso negado")));
    }

    @Test
    void deveEncerrarEventoLiquidarApenasPendentesPagarPremiosHalfUpEAtualizarSaldos() throws Exception {
        ApostadorFixture apostador1 = criarApostadorComUsuario("liq1", new BigDecimal("100.00"));
        ApostadorFixture apostador2 = criarApostadorComUsuario("liq2", new BigDecimal("100.00"));
        Evento evento = criarEventoNoBanco(StatusEvento.ABERTO, LocalDateTime.now().plusDays(3));
        OpcaoAposta opcaoVencedora = criarOpcaoNoBanco(evento, "Vitória Casa", new BigDecimal("2.35"));
        OpcaoAposta opcaoPerdedora = criarOpcaoNoBanco(evento, "Empate", new BigDecimal("3.20"));

        SessaoAutenticada sessao1 = autenticar(apostador1.email(), "aposta123");
        SessaoAutenticada sessao2 = autenticar(apostador2.email(), "aposta123");

        // 10.50 * 2.35 = 24.675 -> D5 HALF_UP = 24.68
        ApostaResponseDTO apostaGanha1 = apostarViaApi(sessao1, opcaoVencedora.getId(), new BigDecimal("10.50"));
        // 20.00 * 2.35 = 47.00
        ApostaResponseDTO apostaGanha2 = apostarViaApi(sessao2, opcaoVencedora.getId(), new BigDecimal("20.00"));
        // Aposta perdedora
        ApostaResponseDTO apostaPerdida = apostarViaApi(sessao2, opcaoPerdedora.getId(), new BigDecimal("15.00"));

        // Aposta não-PENDENTE pré-existente no mesmo evento não deve ser reliquidada
        Aposta apostaPreAnulada = salvarApostaNoBanco(
                apostador1.apostador(),
                opcaoVencedora,
                new BigDecimal("5.00"),
                new BigDecimal("2.35"),
                new BigDecimal("99.99"),
                StatusAposta.ANULADA);

        SessaoAutenticada sessaoAdmin = autenticar("admin", "admin123");
        MvcResult result = mockMvc.perform(comAutenticacaoECsrf(
                        post("/api/eventos/{id}/encerramento", evento.getId()), sessaoAdmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new EncerramentoEventoRequestDTO(opcaoVencedora.getId()))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.eventoId", is(evento.getId().intValue())))
                .andExpect(jsonPath("$.statusEvento", is("ENCERRADO")))
                .andExpect(jsonPath("$.opcaoVencedoraId", is(opcaoVencedora.getId().intValue())))
                .andExpect(jsonPath("$.ganhas", is(2)))
                .andExpect(jsonPath("$.perdidas", is(1)))
                .andReturn();

        LiquidacaoResumoResponseDTO resumo = objectMapper.readValue(
                result.getResponse().getContentAsString(), LiquidacaoResumoResponseDTO.class);
        assertThat(resumo.totalPago()).isEqualByComparingTo("71.68");
        assertThat(resumo.totalPago().scale()).isEqualTo(2);

        Evento eventoAtualizado = eventoRepository.findById(evento.getId()).orElseThrow();
        assertThat(eventoAtualizado.getStatus()).isEqualTo(StatusEvento.ENCERRADO);

        Aposta g1 = apostaRepository.findById(apostaGanha1.id()).orElseThrow();
        Aposta g2 = apostaRepository.findById(apostaGanha2.id()).orElseThrow();
        Aposta p1 = apostaRepository.findById(apostaPerdida.id()).orElseThrow();
        Aposta pre = apostaRepository.findById(apostaPreAnulada.getId()).orElseThrow();

        assertThat(g1.getStatus()).isEqualTo(StatusAposta.GANHA);
        assertThat(g1.getPremio()).isEqualByComparingTo("24.68");
        assertThat(g2.getStatus()).isEqualTo(StatusAposta.GANHA);
        assertThat(g2.getPremio()).isEqualByComparingTo("47.00");
        assertThat(p1.getStatus()).isEqualTo(StatusAposta.PERDIDA);
        assertThat(p1.getPremio()).isNull();
        assertThat(pre.getStatus()).isEqualTo(StatusAposta.ANULADA);
        assertThat(pre.getPremio()).isEqualByComparingTo("99.99");

        // Saldo apostador1: 100.00 - 10.50 + 24.68 = 114.18
        Apostador a1Banco = apostadorRepository.findById(apostador1.apostador().getId()).orElseThrow();
        assertThat(a1Banco.getSaldo()).isEqualByComparingTo("114.18");

        // Saldo apostador2: 100.00 - 20.00 - 15.00 + 47.00 = 112.00
        Apostador a2Banco = apostadorRepository.findById(apostador2.apostador().getId()).orElseThrow();
        assertThat(a2Banco.getSaldo()).isEqualByComparingTo("112.00");

        List<Transacao> premiosA1 = transacaoRepository.buscarExtrato(
                apostador1.apostador().getId(), TipoTransacao.PREMIO, null, null, Pageable.unpaged()).getContent();
        assertThat(premiosA1).hasSize(1);
        assertThat(premiosA1.get(0).getValor()).isEqualByComparingTo("24.68");
        assertThat(premiosA1.get(0).getSaldoApos()).isEqualByComparingTo("114.18");
        assertThat(premiosA1.get(0).getApostaId()).isEqualTo(apostaGanha1.id());

        List<Transacao> premiosA2 = transacaoRepository.buscarExtrato(
                apostador2.apostador().getId(), TipoTransacao.PREMIO, null, null, Pageable.unpaged()).getContent();
        assertThat(premiosA2).hasSize(1);
        assertThat(premiosA2.get(0).getValor()).isEqualByComparingTo("47.00");
        assertThat(premiosA2.get(0).getSaldoApos()).isEqualByComparingTo("112.00");
        assertThat(premiosA2.get(0).getApostaId()).isEqualTo(apostaGanha2.id());
    }

    @Test
    void deveEncerrarEventoSemApostasComResumoZerado() throws Exception {
        Evento evento = criarEventoNoBanco(StatusEvento.ABERTO, LocalDateTime.now().plusDays(2));
        OpcaoAposta opcao = criarOpcaoNoBanco(evento, "Vitória", new BigDecimal("2.00"));
        SessaoAutenticada sessaoAdmin = autenticar("admin", "admin123");

        MvcResult result = mockMvc.perform(comAutenticacaoECsrf(
                        post("/api/eventos/{id}/encerramento", evento.getId()), sessaoAdmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new EncerramentoEventoRequestDTO(opcao.getId()))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.eventoId", is(evento.getId().intValue())))
                .andExpect(jsonPath("$.statusEvento", is("ENCERRADO")))
                .andExpect(jsonPath("$.opcaoVencedoraId", is(opcao.getId().intValue())))
                .andExpect(jsonPath("$.ganhas", is(0)))
                .andExpect(jsonPath("$.perdidas", is(0)))
                .andReturn();

        LiquidacaoResumoResponseDTO resumo = objectMapper.readValue(
                result.getResponse().getContentAsString(), LiquidacaoResumoResponseDTO.class);
        assertThat(resumo.totalPago()).isEqualByComparingTo("0.00");
        assertThat(eventoRepository.findById(evento.getId()).orElseThrow().getStatus())
                .isEqualTo(StatusEvento.ENCERRADO);
    }

    @Test
    void deveCancelarEventoAnularApostasPendentesEEstornarSaldosViaUc16() throws Exception {
        ApostadorFixture apostador1 = criarApostadorComUsuario("canc1", new BigDecimal("100.00"));
        ApostadorFixture apostador2 = criarApostadorComUsuario("canc2", new BigDecimal("100.00"));
        Evento evento = criarEventoNoBanco(StatusEvento.ABERTO, LocalDateTime.now().plusDays(3));
        OpcaoAposta opcao1 = criarOpcaoNoBanco(evento, "Vitória A", new BigDecimal("1.80"));
        OpcaoAposta opcao2 = criarOpcaoNoBanco(evento, "Vitória B", new BigDecimal("2.40"));

        SessaoAutenticada sessao1 = autenticar(apostador1.email(), "aposta123");
        SessaoAutenticada sessao2 = autenticar(apostador2.email(), "aposta123");

        ApostaResponseDTO aposta1 = apostarViaApi(sessao1, opcao1.getId(), new BigDecimal("25.00"));
        ApostaResponseDTO aposta2 = apostarViaApi(sessao2, opcao2.getId(), new BigDecimal("40.50"));

        // Aposta não-PENDENTE pré-existente no evento não deve ser estornada
        Aposta apostaNaoPendente = salvarApostaNoBanco(
                apostador1.apostador(),
                opcao1,
                new BigDecimal("10.00"),
                new BigDecimal("1.80"),
                null,
                StatusAposta.PERDIDA);

        SessaoAutenticada sessaoAdmin = autenticar("admin", "admin123");
        MvcResult result = mockMvc.perform(comAutenticacaoECsrf(
                        post("/api/eventos/{id}/cancelamento", evento.getId()), sessaoAdmin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.eventoId", is(evento.getId().intValue())))
                .andExpect(jsonPath("$.statusEvento", is("CANCELADO")))
                .andExpect(jsonPath("$.anuladas", is(2)))
                .andReturn();

        CancelamentoResumoResponseDTO resumo = objectMapper.readValue(
                result.getResponse().getContentAsString(), CancelamentoResumoResponseDTO.class);
        assertThat(resumo.totalEstornado()).isEqualByComparingTo("65.50");
        assertThat(resumo.totalEstornado().scale()).isEqualTo(2);

        assertThat(eventoRepository.findById(evento.getId()).orElseThrow().getStatus())
                .isEqualTo(StatusEvento.CANCELADO);

        Aposta a1Banco = apostaRepository.findById(aposta1.id()).orElseThrow();
        Aposta a2Banco = apostaRepository.findById(aposta2.id()).orElseThrow();
        Aposta naoPendenteBanco = apostaRepository.findById(apostaNaoPendente.getId()).orElseThrow();

        assertThat(a1Banco.getStatus()).isEqualTo(StatusAposta.ANULADA);
        assertThat(a1Banco.getPremio()).isNull();
        assertThat(a2Banco.getStatus()).isEqualTo(StatusAposta.ANULADA);
        assertThat(a2Banco.getPremio()).isNull();
        assertThat(naoPendenteBanco.getStatus()).isEqualTo(StatusAposta.PERDIDA);

        assertThat(apostadorRepository.findById(apostador1.apostador().getId()).orElseThrow().getSaldo())
                .isEqualByComparingTo("100.00");
        assertThat(apostadorRepository.findById(apostador2.apostador().getId()).orElseThrow().getSaldo())
                .isEqualByComparingTo("100.00");

        List<Transacao> estornos1 = transacaoRepository.buscarExtrato(
                apostador1.apostador().getId(), TipoTransacao.ESTORNO, null, null, Pageable.unpaged()).getContent();
        assertThat(estornos1).hasSize(1);
        assertThat(estornos1.get(0).getValor()).isEqualByComparingTo("25.00");
        assertThat(estornos1.get(0).getSaldoApos()).isEqualByComparingTo("100.00");
        assertThat(estornos1.get(0).getApostaId()).isEqualTo(aposta1.id());

        List<Transacao> estornos2 = transacaoRepository.buscarExtrato(
                apostador2.apostador().getId(), TipoTransacao.ESTORNO, null, null, Pageable.unpaged()).getContent();
        assertThat(estornos2).hasSize(1);
        assertThat(estornos2.get(0).getValor()).isEqualByComparingTo("40.50");
        assertThat(estornos2.get(0).getSaldoApos()).isEqualByComparingTo("100.00");
        assertThat(estornos2.get(0).getApostaId()).isEqualTo(aposta2.id());
    }

    @Test
    void deveRetornar409EmDuplaLiquidacaoEventoCanceladoEOpcaoDeOutroEvento() throws Exception {
        Evento eventoAberto = criarEventoNoBanco(StatusEvento.ABERTO, LocalDateTime.now().plusDays(2));
        OpcaoAposta opcaoDoEvento = criarOpcaoNoBanco(eventoAberto, "Vitória", new BigDecimal("2.00"));

        Evento outroEvento = criarEventoNoBanco(StatusEvento.ABERTO, LocalDateTime.now().plusDays(4));
        OpcaoAposta opcaoDeOutroEvento = criarOpcaoNoBanco(outroEvento, "Empate", new BigDecimal("3.00"));

        Evento eventoCancelado = criarEventoNoBanco(StatusEvento.CANCELADO, LocalDateTime.now().plusDays(5));
        OpcaoAposta opcaoDeCancelado = criarOpcaoNoBanco(eventoCancelado, "Vitória", new BigDecimal("2.10"));

        SessaoAutenticada sessaoAdmin = autenticar("admin", "admin123");

        // Opção de outro evento -> 409 e evento permanece ABERTO
        mockMvc.perform(comAutenticacaoECsrf(
                        post("/api/eventos/{id}/encerramento", eventoAberto.getId()), sessaoAdmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new EncerramentoEventoRequestDTO(opcaoDeOutroEvento.getId()))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status", is(409)))
                .andExpect(jsonPath("$.mensagem", is("A opção vencedora informada não pertence a este evento")))
                .andExpect(jsonPath("$.campos", empty()));
        assertThat(eventoRepository.findById(eventoAberto.getId()).orElseThrow().getStatus())
                .isEqualTo(StatusEvento.ABERTO);

        // Primeiro encerramento -> 200 OK
        mockMvc.perform(comAutenticacaoECsrf(
                        post("/api/eventos/{id}/encerramento", eventoAberto.getId()), sessaoAdmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new EncerramentoEventoRequestDTO(opcaoDoEvento.getId()))))
                .andExpect(status().isOk());

        // Dupla liquidação -> 409
        mockMvc.perform(comAutenticacaoECsrf(
                        post("/api/eventos/{id}/encerramento", eventoAberto.getId()), sessaoAdmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new EncerramentoEventoRequestDTO(opcaoDoEvento.getId()))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status", is(409)))
                .andExpect(jsonPath("$.mensagem", is("Evento já liquidado")))
                .andExpect(jsonPath("$.campos", empty()));

        // Encerrar evento CANCELADO -> 409
        mockMvc.perform(comAutenticacaoECsrf(
                        post("/api/eventos/{id}/encerramento", eventoCancelado.getId()), sessaoAdmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new EncerramentoEventoRequestDTO(opcaoDeCancelado.getId()))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status", is(409)))
                .andExpect(jsonPath("$.mensagem", is("Não é possível encerrar um evento cancelado")))
                .andExpect(jsonPath("$.campos", empty()));
    }

    @ParameterizedTest
    @EnumSource(value = StatusEvento.class, names = {"ENCERRADO", "CANCELADO"})
    void deveRetornar409AoCancelarEventoJaEncerradoOuCancelado(StatusEvento statusBloqueado) throws Exception {
        Evento evento = criarEventoNoBanco(statusBloqueado, LocalDateTime.now().plusDays(2));
        SessaoAutenticada sessaoAdmin = autenticar("admin", "admin123");

        mockMvc.perform(comAutenticacaoECsrf(
                        post("/api/eventos/{id}/cancelamento", evento.getId()), sessaoAdmin))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status", is(409)))
                .andExpect(jsonPath("$.mensagem", is("Apenas eventos com status ABERTO podem ser cancelados")))
                .andExpect(jsonPath("$.campos", empty()));

        assertThat(eventoRepository.findById(evento.getId()).orElseThrow().getStatus())
                .isEqualTo(statusBloqueado);
    }

    @Test
    void deveRetornar404QuandoEventoOuOpcaoVencedoraNaoExistir() throws Exception {
        Evento evento = criarEventoNoBanco(StatusEvento.ABERTO, LocalDateTime.now().plusDays(2));
        SessaoAutenticada sessaoAdmin = autenticar("admin", "admin123");

        mockMvc.perform(comAutenticacaoECsrf(post("/api/eventos/999999/encerramento"), sessaoAdmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"opcaoVencedoraId\": 1}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status", is(404)))
                .andExpect(jsonPath("$.mensagem", is("Registro não encontrado com o id: 999999")));

        mockMvc.perform(comAutenticacaoECsrf(post("/api/eventos/999999/cancelamento"), sessaoAdmin))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status", is(404)))
                .andExpect(jsonPath("$.mensagem", is("Registro não encontrado com o id: 999999")));

        mockMvc.perform(comAutenticacaoECsrf(
                        post("/api/eventos/{id}/encerramento", evento.getId()), sessaoAdmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"opcaoVencedoraId\": 999999}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status", is(404)))
                .andExpect(jsonPath("$.mensagem", is("Registro não encontrado com o id: 999999")));

        assertThat(eventoRepository.findById(evento.getId()).orElseThrow().getStatus())
                .isEqualTo(StatusEvento.ABERTO);
    }

    @ParameterizedTest
    @MethodSource("payloadsInvalidosEncerramento")
    void deveRetornar400ParaIdInvalidoOuPayloadInvalidoNoEncerramentoECancelamento(
            String pathId,
            String payloadJson,
            String campoEsperado,
            boolean testarCancelamento) throws Exception {
        SessaoAutenticada sessaoAdmin = autenticar("admin", "admin123");
        String urlId = pathId != null
                ? pathId
                : String.valueOf(criarEventoNoBanco(StatusEvento.ABERTO, LocalDateTime.now().plusDays(2)).getId());

        var encerramento = mockMvc.perform(comAutenticacaoECsrf(
                        post("/api/eventos/{id}/encerramento", urlId), sessaoAdmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payloadJson))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)));

        if (campoEsperado != null) {
            encerramento.andExpect(jsonPath("$.mensagem", is("Erro de validação nos dados enviados")))
                    .andExpect(jsonPath("$.campos[*].campo", hasItem(campoEsperado)));
        }

        if (testarCancelamento) {
            mockMvc.perform(comAutenticacaoECsrf(
                            post("/api/eventos/{id}/cancelamento", urlId), sessaoAdmin))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.status", is(400)));
        }
    }

    @Test
    void deveFazerRollbackIntegralQuandoFalhaSimuladaOcorrerNoMeioDaLiquidacao() throws Exception {
        ApostadorFixture apostador1 = criarApostadorComUsuario("rb_liq1", new BigDecimal("100.00"));
        ApostadorFixture apostador2 = criarApostadorComUsuario("rb_liq2", new BigDecimal("100.00"));
        Evento evento = criarEventoNoBanco(StatusEvento.ABERTO, LocalDateTime.now().plusDays(2));
        OpcaoAposta opcaoVencedora = criarOpcaoNoBanco(evento, "Vitória Casa", new BigDecimal("2.00"));
        OpcaoAposta opcaoPerdedora = criarOpcaoNoBanco(evento, "Empate", new BigDecimal("3.00"));

        SessaoAutenticada sessao1 = autenticar(apostador1.email(), "aposta123");
        SessaoAutenticada sessao2 = autenticar(apostador2.email(), "aposta123");

        ApostaResponseDTO aposta1 = apostarViaApi(sessao1, opcaoVencedora.getId(), new BigDecimal("20.00"));
        ApostaResponseDTO aposta2 = apostarViaApi(sessao2, opcaoVencedora.getId(), new BigDecimal("30.00"));
        ApostaResponseDTO aposta3 = apostarViaApi(sessao2, opcaoPerdedora.getId(), new BigDecimal("10.00"));

        SessaoAutenticada sessaoAdmin = autenticar("admin", "admin123");
        AtomicInteger chamadasPremio = new AtomicInteger(0);

        String respostaErro;
        try {
            doAnswer(inv -> {
                if (chamadasPremio.incrementAndGet() == 2) {
                    throw new RuntimeException("Falha simulada sensível no meio da liquidação");
                }
                return inv.callRealMethod();
            }).when(carteiraService).registrarTransacao(
                    any(Apostador.class), eq(TipoTransacao.PREMIO), any(BigDecimal.class), any());

            MvcResult result = mockMvc.perform(comAutenticacaoECsrf(
                            post("/api/eventos/{id}/encerramento", evento.getId()), sessaoAdmin)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(
                                    new EncerramentoEventoRequestDTO(opcaoVencedora.getId()))))
                    .andExpect(status().isInternalServerError())
                    .andExpect(jsonPath("$.status", is(500)))
                    .andExpect(jsonPath("$.mensagem", is("Erro interno inesperado no servidor")))
                    .andExpect(jsonPath("$.campos", empty()))
                    .andReturn();
            respostaErro = result.getResponse().getContentAsString();
        } finally {
            reset(carteiraService);
        }

        assertThat(respostaErro).doesNotContain("Falha simulada sensível");
        assertThat(respostaErro).doesNotContain("LiquidacaoService");

        // Rollback completo: evento, apostas, saldos e transações inalterados
        assertThat(eventoRepository.findById(evento.getId()).orElseThrow().getStatus())
                .isEqualTo(StatusEvento.ABERTO);

        for (Long apostaId : List.of(aposta1.id(), aposta2.id(), aposta3.id())) {
            Aposta a = apostaRepository.findById(apostaId).orElseThrow();
            assertThat(a.getStatus()).isEqualTo(StatusAposta.PENDENTE);
            assertThat(a.getPremio()).isNull();
        }

        assertThat(apostadorRepository.findById(apostador1.apostador().getId()).orElseThrow().getSaldo())
                .isEqualByComparingTo("80.00");
        assertThat(apostadorRepository.findById(apostador2.apostador().getId()).orElseThrow().getSaldo())
                .isEqualByComparingTo("60.00");

        assertThat(transacaoRepository.buscarExtrato(
                apostador1.apostador().getId(), TipoTransacao.PREMIO, null, null, Pageable.unpaged()).getContent())
                .isEmpty();
        assertThat(transacaoRepository.buscarExtrato(
                apostador2.apostador().getId(), TipoTransacao.PREMIO, null, null, Pageable.unpaged()).getContent())
                .isEmpty();
    }

    @Test
    void deveFazerRollbackIntegralQuandoFalhaSimuladaOcorrerNoMeioDoCancelamento() throws Exception {
        ApostadorFixture apostador1 = criarApostadorComUsuario("rb_canc1", new BigDecimal("100.00"));
        ApostadorFixture apostador2 = criarApostadorComUsuario("rb_canc2", new BigDecimal("100.00"));
        Evento evento = criarEventoNoBanco(StatusEvento.ABERTO, LocalDateTime.now().plusDays(2));
        OpcaoAposta opcao = criarOpcaoNoBanco(evento, "Vitória Casa", new BigDecimal("2.00"));

        SessaoAutenticada sessao1 = autenticar(apostador1.email(), "aposta123");
        SessaoAutenticada sessao2 = autenticar(apostador2.email(), "aposta123");

        ApostaResponseDTO aposta1 = apostarViaApi(sessao1, opcao.getId(), new BigDecimal("25.00"));
        ApostaResponseDTO aposta2 = apostarViaApi(sessao2, opcao.getId(), new BigDecimal("35.00"));

        SessaoAutenticada sessaoAdmin = autenticar("admin", "admin123");
        AtomicInteger chamadasEstorno = new AtomicInteger(0);

        String respostaErro;
        try {
            doAnswer(inv -> {
                if (chamadasEstorno.incrementAndGet() == 2) {
                    throw new RuntimeException("Falha simulada sensível no meio do cancelamento");
                }
                return inv.callRealMethod();
            }).when(carteiraService).registrarTransacao(
                    any(Apostador.class), eq(TipoTransacao.ESTORNO), any(BigDecimal.class), any());

            MvcResult result = mockMvc.perform(comAutenticacaoECsrf(
                            post("/api/eventos/{id}/cancelamento", evento.getId()), sessaoAdmin))
                    .andExpect(status().isInternalServerError())
                    .andExpect(jsonPath("$.status", is(500)))
                    .andExpect(jsonPath("$.mensagem", is("Erro interno inesperado no servidor")))
                    .andExpect(jsonPath("$.campos", empty()))
                    .andReturn();
            respostaErro = result.getResponse().getContentAsString();
        } finally {
            reset(carteiraService);
        }

        assertThat(respostaErro).doesNotContain("Falha simulada sensível");
        assertThat(respostaErro).doesNotContain("LiquidacaoService");

        assertThat(eventoRepository.findById(evento.getId()).orElseThrow().getStatus())
                .isEqualTo(StatusEvento.ABERTO);

        for (Long apostaId : List.of(aposta1.id(), aposta2.id())) {
            Aposta a = apostaRepository.findById(apostaId).orElseThrow();
            assertThat(a.getStatus()).isEqualTo(StatusAposta.PENDENTE);
            assertThat(a.getPremio()).isNull();
        }

        assertThat(apostadorRepository.findById(apostador1.apostador().getId()).orElseThrow().getSaldo())
                .isEqualByComparingTo("75.00");
        assertThat(apostadorRepository.findById(apostador2.apostador().getId()).orElseThrow().getSaldo())
                .isEqualByComparingTo("65.00");

        assertThat(transacaoRepository.buscarExtrato(
                apostador1.apostador().getId(), TipoTransacao.ESTORNO, null, null, Pageable.unpaged()).getContent())
                .isEmpty();
        assertThat(transacaoRepository.buscarExtrato(
                apostador2.apostador().getId(), TipoTransacao.ESTORNO, null, null, Pageable.unpaged()).getContent())
                .isEmpty();
    }

    private static Stream<org.junit.jupiter.params.provider.Arguments> payloadsInvalidosEncerramento() {
        return Stream.of(
                org.junit.jupiter.params.provider.Arguments.of("abc", "{\"opcaoVencedoraId\": 1}", null, true),
                org.junit.jupiter.params.provider.Arguments.of(null, "{\"opcaoVencedoraId\": null}", "opcaoVencedoraId", false),
                org.junit.jupiter.params.provider.Arguments.of(null, "{\"opcaoVencedoraId\": 0}", "opcaoVencedoraId", false),
                org.junit.jupiter.params.provider.Arguments.of(null, "{\"opcaoVencedoraId\": -5}", "opcaoVencedoraId", false),
                org.junit.jupiter.params.provider.Arguments.of(null, "{\"opcaoVencedoraId\": ", null, false)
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
