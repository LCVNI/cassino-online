package com.uneb.lp3.cassino.config;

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
import com.uneb.lp3.cassino.repository.ApostadorRepository;
import com.uneb.lp3.cassino.repository.AppUserRepository;
import com.uneb.lp3.cassino.repository.EventoRepository;
import com.uneb.lp3.cassino.repository.OpcaoApostaRepository;
import com.uneb.lp3.cassino.repository.TransacaoRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.domain.Sort;
import org.springframework.security.crypto.password.PasswordEncoder;

@Configuration
public class DadosIniciais {

    @Bean
    public CommandLineRunner initDatabase(
            EventoRepository eventoRepository,
            OpcaoApostaRepository opcaoApostaRepository,
            ApostadorRepository apostadorRepository,
            AppUserRepository appUserRepository,
            ApostaRepository apostaRepository,
            TransacaoRepository transacaoRepository,
            PasswordEncoder passwordEncoder) {
        return args -> {
            if (eventoRepository.count() == 0) {
                LocalDateTime agora = LocalDateTime.now().withSecond(0).withNano(0);
                eventoRepository.saveAll(List.of(
                        new Evento("Bahia x Vitória", "Futebol", agora.plusDays(2), StatusEvento.ABERTO),
                        new Evento("Flamengo x Palmeiras", "Futebol", agora.plusDays(5), StatusEvento.ABERTO),
                        new Evento("Lakers x Celtics", "Basquete", agora.plusDays(3), StatusEvento.ABERTO),
                        new Evento("FURIA x MIBR", "Esports", agora.minusHours(2), StatusEvento.ABERTO),
                        new Evento("Djokovic x Alcaraz", "Tênis", agora.minusDays(1), StatusEvento.ENCERRADO),
                        new Evento("Verstappen x Hamilton", "Automobilismo", agora.plusDays(1), StatusEvento.CANCELADO),
                        new Evento("Brasil x Argentina", "Futebol", agora.plusDays(4), StatusEvento.ABERTO),
                        new Evento("Real Madrid x Barcelona", "Futebol", agora.plusDays(6), StatusEvento.ABERTO),
                        new Evento("Pereira x Ankalaev", "MMA", agora.plusDays(1).plusHours(5), StatusEvento.ABERTO),
                        new Evento("Brasil x Itália", "Vôlei", agora.plusHours(6), StatusEvento.ABERTO),
                        new Evento("Warriors x Nuggets", "Basquete", agora.plusDays(2).plusHours(3), StatusEvento.ABERTO),
                        new Evento("Team Liquid x NAVI", "Esports", agora.plusHours(10), StatusEvento.ABERTO),
                        new Evento("Sinner x Alcaraz", "Tênis", agora.plusDays(3).plusHours(4), StatusEvento.ABERTO),
                        new Evento("Norris x Leclerc", "Automobilismo", agora.plusDays(5).plusHours(2), StatusEvento.ABERTO)
                ));
            }

            if (opcaoApostaRepository.count() == 0) {
                List<Evento> eventos = eventoRepository.findAll(Sort.by(Sort.Direction.ASC, "id"));
                if (eventos.size() >= 8) {
                    Evento bahiaVitoria = eventos.get(0);
                    Evento flamengoPalmeiras = eventos.get(1);
                    Evento lakersCeltics = eventos.get(2);
                    Evento furiaMibr = eventos.get(3);
                    Evento djokovicAlcaraz = eventos.get(4);
                    Evento verstappenHamilton = eventos.get(5);
                    Evento brasilArgentina = eventos.get(6);
                    Evento realBarcelona = eventos.get(7);

                    opcaoApostaRepository.saveAll(List.of(
                            new OpcaoAposta(bahiaVitoria, "Vitória Bahia", new BigDecimal("2.10")),
                            new OpcaoAposta(bahiaVitoria, "Empate", new BigDecimal("3.25")),
                            new OpcaoAposta(bahiaVitoria, "Vitória Vitória", new BigDecimal("3.40")),
                            new OpcaoAposta(flamengoPalmeiras, "Vitória Flamengo", new BigDecimal("1.95")),
                            new OpcaoAposta(flamengoPalmeiras, "Vitória Palmeiras", new BigDecimal("2.80")),
                            new OpcaoAposta(lakersCeltics, "Vitória Lakers", new BigDecimal("1.85")),
                            new OpcaoAposta(lakersCeltics, "Vitória Celtics", new BigDecimal("2.05")),
                            new OpcaoAposta(furiaMibr, "Vitória FURIA", new BigDecimal("1.70")),
                            new OpcaoAposta(furiaMibr, "Vitória MIBR", new BigDecimal("2.20")),
                            new OpcaoAposta(djokovicAlcaraz, "Vitória Djokovic", new BigDecimal("1.90")),
                            new OpcaoAposta(djokovicAlcaraz, "Vitória Alcaraz", new BigDecimal("2.00")),
                            new OpcaoAposta(verstappenHamilton, "Vitória Verstappen", new BigDecimal("2.20")),
                            new OpcaoAposta(verstappenHamilton, "Vitória Hamilton", new BigDecimal("1.75")),
                            new OpcaoAposta(brasilArgentina, "Vitória Brasil", new BigDecimal("1.95")),
                            new OpcaoAposta(brasilArgentina, "Empate", new BigDecimal("3.10")),
                            new OpcaoAposta(realBarcelona, "Vitória Real Madrid", new BigDecimal("2.15")),
                            new OpcaoAposta(realBarcelona, "Vitória Barcelona", new BigDecimal("2.90"))
                    ));

                    if (eventos.size() >= 14) {
                        Evento pereiraAnkalaev = eventos.get(8);
                        Evento brasilItalia = eventos.get(9);
                        Evento warriorsNuggets = eventos.get(10);
                        Evento liquidNavi = eventos.get(11);
                        Evento sinnerAlcaraz = eventos.get(12);
                        Evento norrisLeclerc = eventos.get(13);

                        opcaoApostaRepository.saveAll(List.of(
                                new OpcaoAposta(pereiraAnkalaev, "Alex Pereira (KO/TKO)", new BigDecimal("2.35")),
                                new OpcaoAposta(pereiraAnkalaev, "Magomed Ankalaev", new BigDecimal("1.80")),
                                new OpcaoAposta(pereiraAnkalaev, "Luta vai à decisão", new BigDecimal("3.10")),
                                new OpcaoAposta(brasilItalia, "Vitória Brasil", new BigDecimal("1.88")),
                                new OpcaoAposta(brasilItalia, "Vitória Itália", new BigDecimal("2.02")),
                                new OpcaoAposta(warriorsNuggets, "Vitória Warriors", new BigDecimal("2.45")),
                                new OpcaoAposta(warriorsNuggets, "Vitória Nuggets", new BigDecimal("1.65")),
                                new OpcaoAposta(liquidNavi, "Vitória Team Liquid", new BigDecimal("2.15")),
                                new OpcaoAposta(liquidNavi, "Vitória NAVI", new BigDecimal("1.75")),
                                new OpcaoAposta(sinnerAlcaraz, "Vitória Sinner", new BigDecimal("1.92")),
                                new OpcaoAposta(sinnerAlcaraz, "Vitória Alcaraz", new BigDecimal("1.98")),
                                new OpcaoAposta(norrisLeclerc, "Vitória Norris", new BigDecimal("2.30")),
                                new OpcaoAposta(norrisLeclerc, "Vitória Leclerc", new BigDecimal("2.60")),
                                new OpcaoAposta(norrisLeclerc, "Outro vencedor", new BigDecimal("3.40"))
                        ));
                    }
                }
            }

            if (apostadorRepository.count() == 0) {
                BigDecimal zero = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
                LocalDate hojeDezoitoAnos = LocalDate.now().minusYears(18);
                LocalDate quaseDezoitoAnos = hojeDezoitoAnos.plusDays(1);

                Apostador maria = new Apostador("Maria Silva", "maria.silva@email.com", LocalDate.of(1998, 5, 14), zero);
                Apostador joao = new Apostador("João Santos", "joao.santos@email.com", LocalDate.of(1995, 9, 22), new BigDecimal("920.00"));
                joao.setLimiteDiario(new BigDecimal("500.00"));
                Apostador ana = new Apostador("Ana Oliveira", "ana.oliveira@email.com", LocalDate.of(2001, 2, 10), new BigDecimal("210.00"));
                Apostador carlos = new Apostador("Carlos Souza", "carlos.souza@email.com", LocalDate.of(1990, 11, 3), new BigDecimal("590.00"));
                Apostador lucas = new Apostador("Lucas Pereira", "lucas.pereira@email.com", hojeDezoitoAnos, new BigDecimal("0.50"));
                Apostador rafael = new Apostador("Rafael Costa", "rafael.costa@email.com", quaseDezoitoAnos, zero);

                apostadorRepository.saveAll(List.of(maria, joao, ana, carlos, lucas, rafael));
            }

            if (!appUserRepository.existsByUsernameIgnoreCase("admin")) {
                appUserRepository.save(new AppUser(
                        "admin",
                        passwordEncoder.encode("admin123"),
                        Role.ADMIN,
                        null
                ));
            }

            List<String> emailsIniciais = List.of(
                    "maria.silva@email.com",
                    "joao.santos@email.com",
                    "ana.oliveira@email.com",
                    "carlos.souza@email.com",
                    "lucas.pereira@email.com",
                    "rafael.costa@email.com"
            );
            for (Apostador apostador : apostadorRepository.findAll(Sort.by(Sort.Direction.ASC, "id"))) {
                if (emailsIniciais.contains(apostador.getEmail())
                        && !appUserRepository.existsByUsernameIgnoreCase(apostador.getEmail())
                        && !appUserRepository.existsByApostadorId(apostador.getId())) {
                    appUserRepository.save(new AppUser(
                            apostador.getEmail(),
                            passwordEncoder.encode("aposta123"),
                            Role.USER,
                            apostador
                    ));
                }
            }

            if (apostaRepository.count() == 0 && transacaoRepository.count() == 0) {
                List<Apostador> apostadores = apostadorRepository.findAll(Sort.by(Sort.Direction.ASC, "id"));
                List<OpcaoAposta> opcoes = opcaoApostaRepository.findAll(Sort.by(Sort.Direction.ASC, "id"));

                if (apostadores.size() >= 6 && opcoes.size() >= 17) {
                    Apostador joao = apostadores.get(1);
                    Apostador ana = apostadores.get(2);
                    Apostador carlos = apostadores.get(3);
                    Apostador lucas = apostadores.get(4);

                    OpcaoAposta opt1BahiaVitoria = opcoes.get(0);
                    OpcaoAposta opt2BahiaEmpate = opcoes.get(1);
                    OpcaoAposta opt6Lakers = opcoes.get(5);
                    OpcaoAposta opt7Celtics = opcoes.get(6);
                    OpcaoAposta opt10Djokovic = opcoes.get(9);
                    OpcaoAposta opt11Alcaraz = opcoes.get(10);
                    OpcaoAposta opt12Verstappen = opcoes.get(11);
                    OpcaoAposta opt14Brasil = opcoes.get(13);

                    GeradorTimestampHistorico ts = new GeradorTimestampHistorico(LocalDateTime.now(), 15);

                    // João Santos (ID 2) — Depósito + 4 apostas (GANHA, PERDIDA, PENDENTE simples, PENDENTE múltipla)
                    LocalDateTime t0 = ts.passo(0);
                    transacaoRepository.save(new Transacao(
                            joao, null, TipoTransacao.DEPOSITO, new BigDecimal("1000.00"), new BigDecimal("1000.00"), t0));

                    LocalDateTime t1 = ts.passo(1);
                    Aposta aposta1 = apostaRepository.save(new Aposta(
                            joao, opt10Djokovic, new BigDecimal("100.00"), new BigDecimal("1.90"),
                            new BigDecimal("190.00"), StatusAposta.GANHA, t1));
                    transacaoRepository.save(new Transacao(
                            joao, aposta1.getId(), TipoTransacao.APOSTA, new BigDecimal("100.00"), new BigDecimal("900.00"), t1));

                    LocalDateTime t2 = ts.passo(2);
                    transacaoRepository.save(new Transacao(
                            joao, aposta1.getId(), TipoTransacao.PREMIO, new BigDecimal("190.00"), new BigDecimal("1090.00"), t2));

                    LocalDateTime t3 = ts.passo(3);
                    Aposta aposta2 = apostaRepository.save(new Aposta(
                            joao, opt11Alcaraz, new BigDecimal("50.00"), new BigDecimal("2.00"),
                            null, StatusAposta.PERDIDA, t3));
                    transacaoRepository.save(new Transacao(
                            joao, aposta2.getId(), TipoTransacao.APOSTA, new BigDecimal("50.00"), new BigDecimal("1040.00"), t3));

                    LocalDateTime t4 = ts.passo(4);
                    Aposta aposta3 = apostaRepository.save(new Aposta(
                            joao, opt1BahiaVitoria, new BigDecimal("80.00"), new BigDecimal("2.10"),
                            null, StatusAposta.PENDENTE, t4));
                    transacaoRepository.save(new Transacao(
                            joao, aposta3.getId(), TipoTransacao.APOSTA, new BigDecimal("80.00"), new BigDecimal("960.00"), t4));

                    LocalDateTime t5 = ts.passo(5);
                    Aposta aposta4 = new Aposta(
                            joao, null, new BigDecimal("40.00"), new BigDecimal("3.89"),
                            null, StatusAposta.PENDENTE, t5);
                    aposta4.adicionarSelecao(new ApostaSelecao(aposta4, opt1BahiaVitoria, new BigDecimal("2.10"), StatusAposta.PENDENTE));
                    aposta4.adicionarSelecao(new ApostaSelecao(aposta4, opt6Lakers, new BigDecimal("1.85"), StatusAposta.PENDENTE));
                    aposta4 = apostaRepository.save(aposta4);
                    transacaoRepository.save(new Transacao(
                            joao, aposta4.getId(), TipoTransacao.APOSTA, new BigDecimal("40.00"), new BigDecimal("920.00"), t5));

                    // Ana Oliveira (ID 3) — Depósito + 3 apostas (PERDIDA, ANULADA, PENDENTE múltipla 3 seleções)
                    LocalDateTime t6 = ts.passo(6);
                    transacaoRepository.save(new Transacao(
                            ana, null, TipoTransacao.DEPOSITO, new BigDecimal("300.00"), new BigDecimal("300.00"), t6));

                    LocalDateTime t7 = ts.passo(7);
                    Aposta aposta5 = apostaRepository.save(new Aposta(
                            ana, opt11Alcaraz, new BigDecimal("60.00"), new BigDecimal("2.00"),
                            null, StatusAposta.PERDIDA, t7));
                    transacaoRepository.save(new Transacao(
                            ana, aposta5.getId(), TipoTransacao.APOSTA, new BigDecimal("60.00"), new BigDecimal("240.00"), t7));

                    LocalDateTime t8 = ts.passo(8);
                    Aposta aposta6 = apostaRepository.save(new Aposta(
                            ana, opt12Verstappen, new BigDecimal("50.00"), new BigDecimal("2.20"),
                            null, StatusAposta.ANULADA, t8));
                    transacaoRepository.save(new Transacao(
                            ana, aposta6.getId(), TipoTransacao.APOSTA, new BigDecimal("50.00"), new BigDecimal("190.00"), t8));

                    LocalDateTime t9 = ts.passo(9);
                    transacaoRepository.save(new Transacao(
                            ana, aposta6.getId(), TipoTransacao.ESTORNO, new BigDecimal("50.00"), new BigDecimal("240.00"), t9));

                    LocalDateTime t10 = ts.passo(10);
                    Aposta aposta7 = new Aposta(
                            ana, null, new BigDecimal("30.00"), new BigDecimal("12.99"),
                            null, StatusAposta.PENDENTE, t10);
                    aposta7.adicionarSelecao(new ApostaSelecao(aposta7, opt2BahiaEmpate, new BigDecimal("3.25"), StatusAposta.PENDENTE));
                    aposta7.adicionarSelecao(new ApostaSelecao(aposta7, opt7Celtics, new BigDecimal("2.05"), StatusAposta.PENDENTE));
                    aposta7.adicionarSelecao(new ApostaSelecao(aposta7, opt14Brasil, new BigDecimal("1.95"), StatusAposta.PENDENTE));
                    aposta7 = apostaRepository.save(aposta7);
                    transacaoRepository.save(new Transacao(
                            ana, aposta7.getId(), TipoTransacao.APOSTA, new BigDecimal("30.00"), new BigDecimal("210.00"), t10));

                    // Carlos Souza (ID 4) — Depósito + 1 aposta GANHA (lucro +90.00 no mês)
                    LocalDateTime t11 = ts.passo(11);
                    transacaoRepository.save(new Transacao(
                            carlos, null, TipoTransacao.DEPOSITO, new BigDecimal("500.00"), new BigDecimal("500.00"), t11));

                    LocalDateTime t12 = ts.passo(12);
                    Aposta aposta8 = apostaRepository.save(new Aposta(
                            carlos, opt10Djokovic, new BigDecimal("100.00"), new BigDecimal("1.90"),
                            new BigDecimal("190.00"), StatusAposta.GANHA, t12));
                    transacaoRepository.save(new Transacao(
                            carlos, aposta8.getId(), TipoTransacao.APOSTA, new BigDecimal("100.00"), new BigDecimal("400.00"), t12));

                    LocalDateTime t13 = ts.passo(13);
                    transacaoRepository.save(new Transacao(
                            carlos, aposta8.getId(), TipoTransacao.PREMIO, new BigDecimal("190.00"), new BigDecimal("590.00"), t13));

                    // Lucas Pereira (ID 5) — Depósito R$ 0,50 (RNF08 #3: saldo baixo < R$ 1,00)
                    LocalDateTime t14 = ts.passo(14);
                    transacaoRepository.save(new Transacao(
                            lucas, null, TipoTransacao.DEPOSITO, new BigDecimal("0.50"), new BigDecimal("0.50"), t14));
                }
            }
        };
    }

    private static final class GeradorTimestampHistorico {
        private final LocalDateTime agoraReal;
        private final LocalDateTime base;
        private final long passoNanos;

        private GeradorTimestampHistorico(LocalDateTime agoraReal, int totalPassos) {
            this.agoraReal = agoraReal;
            LocalDate hoje = agoraReal.toLocalDate();
            if (hoje.getDayOfMonth() > 1) {
                this.base = hoje.minusDays(1).atTime(10, 0);
                this.passoNanos = Duration.ofMinutes(10).toNanos();
            } else {
                LocalDateTime inicioDia = hoje.atStartOfDay();
                LocalDateTime trintaMinAtras = agoraReal.minusMinutes(30);
                if (!trintaMinAtras.isBefore(inicioDia)) {
                    this.base = trintaMinAtras;
                    this.passoNanos = Duration.ofMinutes(1).toNanos();
                } else {
                    this.base = inicioDia;
                    long nanosDisponiveis = Math.max(0L, Duration.between(inicioDia, agoraReal).toNanos());
                    this.passoNanos = Math.min(Duration.ofSeconds(1).toNanos(), nanosDisponiveis / Math.max(1, totalPassos));
                }
            }
        }

        private LocalDateTime passo(int indice) {
            LocalDateTime candidato = base.plusNanos(passoNanos * indice);
            return candidato.isAfter(agoraReal) ? agoraReal : candidato;
        }
    }
}
