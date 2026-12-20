package com.uneb.lp3.cassino;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.is;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.uneb.lp3.cassino.dto.ApostaRequestDTO;
import com.uneb.lp3.cassino.dto.ApostadorRequestDTO;
import com.uneb.lp3.cassino.dto.CsrfResponseDTO;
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
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.data.domain.Sort;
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
class DadosIniciaisIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private EventoRepository eventoRepository;

    @Autowired
    private OpcaoApostaRepository opcaoApostaRepository;

    @Autowired
    private ApostadorRepository apostadorRepository;

    @Autowired
    private AppUserRepository appUserRepository;

    @Autowired
    private ApostaRepository apostaRepository;

    @Autowired
    private ApostaSelecaoRepository apostaSelecaoRepository;

    @Autowired
    private TransacaoRepository transacaoRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    @Qualifier("initDatabase")
    private CommandLineRunner initDatabase;

    @Test
    void devePopularDadosIniciaisCompletosComRnf08ERankingEIdempotencia() throws Exception {
        LocalDateTime agora = LocalDateTime.now();
        LocalDate hoje = LocalDate.now();

        // 1. Eventos (14 total, IDs 1-8 preservados + 9 a 14)
        List<Evento> eventos = eventoRepository.findAll(Sort.by(Sort.Direction.ASC, "id"));
        assertThat(eventos).hasSize(14);
        assertThat(eventos).extracting(Evento::getId)
                .containsExactly(1L, 2L, 3L, 4L, 5L, 6L, 7L, 8L, 9L, 10L, 11L, 12L, 13L, 14L);
        assertThat(eventos.subList(0, 8)).extracting(Evento::getParticipantes).containsExactly(
                "Bahia x Vitória",
                "Flamengo x Palmeiras",
                "Lakers x Celtics",
                "FURIA x MIBR",
                "Djokovic x Alcaraz",
                "Verstappen x Hamilton",
                "Brasil x Argentina",
                "Real Madrid x Barcelona"
        );
        assertThat(eventos.subList(8, 14)).extracting(Evento::getParticipantes).containsExactly(
                "Pereira x Ankalaev",
                "Brasil x Itália",
                "Warriors x Nuggets",
                "Team Liquid x NAVI",
                "Sinner x Alcaraz",
                "Norris x Leclerc"
        );
        assertThat(eventos.get(0).getStatus()).isEqualTo(StatusEvento.ABERTO);
        assertThat(eventos.get(1).getStatus()).isEqualTo(StatusEvento.ABERTO);
        assertThat(eventos.get(2).getStatus()).isEqualTo(StatusEvento.ABERTO);
        assertThat(eventos.get(3).getStatus()).isEqualTo(StatusEvento.ABERTO);
        assertThat(eventos.get(3).getDataHoraInicio()).isBefore(agora); // RNF08 #2: Evento já iniciado
        assertThat(eventos.get(4).getStatus()).isEqualTo(StatusEvento.ENCERRADO); // RNF08 #1: Evento já encerrado
        assertThat(eventos.get(5).getStatus()).isEqualTo(StatusEvento.CANCELADO);
        assertThat(eventos.get(6).getStatus()).isEqualTo(StatusEvento.ABERTO);
        assertThat(eventos.get(6).getDataHoraInicio()).isAfter(agora);
        assertThat(eventos.get(7).getStatus()).isEqualTo(StatusEvento.ABERTO);
        assertThat(eventos.get(7).getDataHoraInicio()).isAfter(agora);

        // 2. Opções de Aposta (31 total, >= 5, IDs 1-17 preservados, Evento 2 livre de apostas)
        List<OpcaoAposta> todasOpcoes = opcaoApostaRepository.findAll(Sort.by(Sort.Direction.ASC, "id"));
        assertThat(todasOpcoes).hasSize(31);
        assertThat(todasOpcoes.size()).isGreaterThanOrEqualTo(5);
        assertThat(opcaoApostaRepository.findByEventoIdOrderByIdAsc(1L)).hasSize(3);
        assertThat(opcaoApostaRepository.findByEventoIdOrderByIdAsc(2L)).hasSize(2)
                .allSatisfy(op -> assertThat(apostaRepository.existsByOpcaoApostaId(op.getId())).isFalse());
        assertThat(opcaoApostaRepository.findByEventoIdOrderByIdAsc(5L)).hasSize(2);
        assertThat(opcaoApostaRepository.findByEventoIdOrderByIdAsc(6L)).hasSize(2);
        assertThat(opcaoApostaRepository.findByEventoIdOrderByIdAsc(7L)).hasSize(2);
        assertThat(opcaoApostaRepository.findByEventoIdOrderByIdAsc(8L)).hasSize(2);

        // 3. Apostadores (6 total, >= 5, IDs 1-5 preservados + 6 Rafael Costa)
        List<Apostador> apostadores = apostadorRepository.findAll(Sort.by(Sort.Direction.ASC, "id"));
        assertThat(apostadores).hasSize(6);
        assertThat(apostadores).extracting(Apostador::getId).containsExactly(1L, 2L, 3L, 4L, 5L, 6L);

        Apostador maria = apostadores.get(0);
        Apostador joao = apostadores.get(1);
        Apostador ana = apostadores.get(2);
        Apostador carlos = apostadores.get(3);
        Apostador lucas = apostadores.get(4);
        Apostador rafael = apostadores.get(5);

        assertThat(maria.getNome()).isEqualTo("Maria Silva");
        assertThat(maria.getSaldo()).isEqualByComparingTo("0.00");
        assertThat(maria.getLimiteDiario()).isNull();

        assertThat(joao.getNome()).isEqualTo("João Santos");
        assertThat(joao.getSaldo()).isEqualByComparingTo("920.00");
        assertThat(joao.getLimiteDiario()).isEqualByComparingTo("500.00");

        assertThat(ana.getNome()).isEqualTo("Ana Oliveira");
        assertThat(ana.getSaldo()).isEqualByComparingTo("210.00");
        assertThat(ana.getLimiteDiario()).isNull();

        assertThat(carlos.getNome()).isEqualTo("Carlos Souza");
        assertThat(carlos.getSaldo()).isEqualByComparingTo("590.00");
        assertThat(carlos.getLimiteDiario()).isNull();

        assertThat(lucas.getNome()).isEqualTo("Lucas Pereira");
        assertThat(lucas.getDataNascimento()).isEqualTo(hoje.minusYears(18));
        assertThat(lucas.getSaldo()).isEqualByComparingTo("0.50"); // RNF08 #3: saldo baixo < R$ 1,00

        assertThat(rafael.getNome()).isEqualTo("Rafael Costa");
        assertThat(rafael.getDataNascimento()).isEqualTo(hoje.minusYears(18).plusDays(1)); // RNF08 #4: quase 18 anos
        assertThat(rafael.getSaldo()).isEqualByComparingTo("0.00");

        // 4. AppUsers (7 total: admin + 6 USER)
        assertThat(appUserRepository.count()).isEqualTo(7L);
        AppUser admin = appUserRepository.buscarPorUsernameComApostador("admin").orElseThrow();
        assertThat(admin.getRole()).isEqualTo(Role.ADMIN);
        assertThat(admin.getApostador()).isNull();
        assertThat(admin.getPassword()).startsWith("$2");
        assertThat(passwordEncoder.matches("admin123", admin.getPassword())).isTrue();

        List<String> emailsIniciais = List.of(
                "maria.silva@email.com",
                "joao.santos@email.com",
                "ana.oliveira@email.com",
                "carlos.souza@email.com",
                "lucas.pereira@email.com",
                "rafael.costa@email.com"
        );
        for (String email : emailsIniciais) {
            AppUser usuario = appUserRepository.buscarPorUsernameComApostador(email).orElseThrow();
            assertThat(usuario.getRole()).isEqualTo(Role.USER);
            assertThat(usuario.getApostador()).isNotNull();
            assertThat(usuario.getApostador().getEmail()).isEqualTo(email);
            assertThat(usuario.getPassword()).startsWith("$2");
            assertThat(passwordEncoder.matches("aposta123", usuario.getPassword())).isTrue();
        }

        // 5. Apostas (8 total, >= 5, simples + múltiplas, todos os 4 StatusAposta) e ApostaSelecao (5 total, >= 5)
        List<Aposta> apostas = apostaRepository.findAll(Sort.by(Sort.Direction.ASC, "id"));
        assertThat(apostas).hasSize(8);
        assertThat(apostas).extracting(Aposta::getStatus).contains(
                StatusAposta.GANHA,
                StatusAposta.PERDIDA,
                StatusAposta.PENDENTE,
                StatusAposta.ANULADA
        );
        assertThat(apostas).allSatisfy(a -> {
            assertThat(a.getDataHora().getYear()).isEqualTo(hoje.getYear());
            assertThat(a.getDataHora().getMonth()).isEqualTo(hoje.getMonth());
            assertThat(a.getDataHora()).isBeforeOrEqualTo(agora);
        });

        List<ApostaSelecao> selecoes = apostaSelecaoRepository.findAll(Sort.by(Sort.Direction.ASC, "id"));
        assertThat(selecoes).hasSize(5);

        List<Aposta> multiplas = apostas.stream().filter(a -> a.getOpcaoAposta() == null).toList();
        assertThat(multiplas).hasSize(2);
        assertThat(multiplas.get(0).getOddRegistrada()).isEqualByComparingTo("3.89");
        assertThat(multiplas.get(1).getOddRegistrada()).isEqualByComparingTo("12.99");

        // 6. Transações (15 total, >= 5) e reconciliação integral de saldo: Apostador.saldo == sum(Transacao)
        List<Transacao> transacoes = transacaoRepository.findAll(Sort.by(Sort.Direction.ASC, "id"));
        assertThat(transacoes).hasSize(15);
        assertThat(transacoes).allSatisfy(t -> {
            assertThat(t.getDataHora().getYear()).isEqualTo(hoje.getYear());
            assertThat(t.getDataHora().getMonth()).isEqualTo(hoje.getMonth());
            assertThat(t.getDataHora()).isBeforeOrEqualTo(agora);
        });

        Map<Long, List<Transacao>> transacoesPorApostador = transacoes.stream()
                .collect(Collectors.groupingBy(t -> t.getApostador().getId()));
        assertThat(transacoesPorApostador.get(maria.getId())).isNull();
        assertThat(transacoesPorApostador.get(rafael.getId())).isNull();

        for (Apostador apostador : apostadores) {
            List<Transacao> lista = transacoesPorApostador.getOrDefault(apostador.getId(), List.of());
            BigDecimal somaCalculada = lista.stream()
                    .map(t -> t.getTipo() == TipoTransacao.APOSTA ? t.getValor().negate() : t.getValor())
                    .reduce(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP), BigDecimal::add);
            assertThat(apostador.getSaldo()).isEqualByComparingTo(somaCalculada);
        }

        // 7. Ranking no mês corrente pronto: Carlos (+90.00), João (+40.00), Ana (-60.00)
        SessaoAutenticada sessaoAdmin = autenticar("admin", "admin123");
        MvcResult rankingResult = mockMvc.perform(get("/api/ranking")
                        .session(sessaoAdmin.session())
                        .param("size", "20"))
                .andExpect(status().isOk())
                .andReturn();
        PageDTO<RankingItemResponseDTO> ranking = objectMapper.readValue(
                rankingResult.getResponse().getContentAsString(),
                new TypeReference<PageDTO<RankingItemResponseDTO>>() {});
        assertThat(ranking.content()).hasSize(3);
        assertThat(ranking.content()).extracting(RankingItemResponseDTO::apostadorNome)
                .containsExactly("Carlos Souza", "João Santos", "Ana Oliveira");
        assertThat(ranking.content().get(0).lucro()).isEqualByComparingTo("90.00");
        assertThat(ranking.content().get(1).lucro()).isEqualByComparingTo("40.00");
        assertThat(ranking.content().get(2).lucro()).isEqualByComparingTo("-60.00");

        // 8. Cobertura explícita dos 4 cenários de violação do RNF08 (409 Conflict sem mutação)
        SessaoAutenticada sessaoCarlos = autenticar("carlos.souza@email.com", "aposta123");
        // RNF08 #1: Evento já encerrado (Evento 5, opção 10)
        mockMvc.perform(comAutenticacaoECsrf(post("/api/apostas"), sessaoCarlos)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ApostaRequestDTO(10L, new BigDecimal("10.00")))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.mensagem", is("Não é possível apostar em um evento que não está aberto")));

        // RNF08 #2: Evento já iniciado (Evento 4, opção 8)
        mockMvc.perform(comAutenticacaoECsrf(post("/api/apostas"), sessaoCarlos)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ApostaRequestDTO(8L, new BigDecimal("10.00")))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.mensagem", is("Não é possível apostar em um evento que já iniciou")));

        // RNF08 #3: Apostador com saldo baixo (Lucas Pereira 0.50 e Maria Silva 0.00)
        SessaoAutenticada sessaoLucas = autenticar("lucas.pereira@email.com", "aposta123");
        mockMvc.perform(comAutenticacaoECsrf(post("/api/apostas"), sessaoLucas)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ApostaRequestDTO(1L, new BigDecimal("1.00")))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.mensagem", is("Saldo insuficiente para realizar a aposta")));

        SessaoAutenticada sessaoMaria = autenticar("maria.silva@email.com", "aposta123");
        mockMvc.perform(comAutenticacaoECsrf(post("/api/apostas"), sessaoMaria)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ApostaRequestDTO(1L, new BigDecimal("1.00")))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.mensagem", is("Saldo insuficiente para realizar a aposta")));

        // RNF08 #4: Apostador quase com 18 anos (regra RN01 no cadastro via API)
        mockMvc.perform(comAutenticacaoECsrf(post("/api/apostadores"), sessaoAdmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ApostadorRequestDTO(
                                "Menor Quase Dezoito",
                                "quase.dezoito.rnf08@email.com",
                                rafael.getDataNascimento()))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.mensagem", is("É necessário ter 18 anos ou mais para se cadastrar")));

        // 9. Idempotência ao reexecutar CommandLineRunner initDatabase
        long totalEventosAntes = eventoRepository.count();
        long totalOpcoesAntes = opcaoApostaRepository.count();
        long totalApostadoresAntes = apostadorRepository.count();
        long totalAppUsersAntes = appUserRepository.count();
        long totalApostasAntes = apostaRepository.count();
        long totalSelecoesAntes = apostaSelecaoRepository.count();
        long totalTransacoesAntes = transacaoRepository.count();

        assertDoesNotThrow(() -> initDatabase.run());

        assertThat(eventoRepository.count()).isEqualTo(totalEventosAntes);
        assertThat(opcaoApostaRepository.count()).isEqualTo(totalOpcoesAntes);
        assertThat(apostadorRepository.count()).isEqualTo(totalApostadoresAntes);
        assertThat(appUserRepository.count()).isEqualTo(totalAppUsersAntes);
        assertThat(apostaRepository.count()).isEqualTo(totalApostasAntes);
        assertThat(apostaSelecaoRepository.count()).isEqualTo(totalSelecoesAntes);
        assertThat(transacaoRepository.count()).isEqualTo(totalTransacoesAntes);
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
        CsrfState csrfAtualizado = obterCsrf(session);
        return new SessaoAutenticada(session, csrfAtualizado);
    }

    private record CsrfState(String token, String headerName, Cookie cookie) {
    }

    private record SessaoAutenticada(MockHttpSession session, CsrfState csrf) {
    }
}
