package com.uneb.lp3.cassino.config;

import com.uneb.lp3.cassino.enums.Role;
import com.uneb.lp3.cassino.enums.StatusEvento;
import com.uneb.lp3.cassino.model.Apostador;
import com.uneb.lp3.cassino.model.AppUser;
import com.uneb.lp3.cassino.model.Evento;
import com.uneb.lp3.cassino.model.OpcaoAposta;
import com.uneb.lp3.cassino.repository.ApostadorRepository;
import com.uneb.lp3.cassino.repository.AppUserRepository;
import com.uneb.lp3.cassino.repository.EventoRepository;
import com.uneb.lp3.cassino.repository.OpcaoApostaRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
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
                        new Evento("Verstappen x Hamilton", "Automobilismo", agora.plusDays(1), StatusEvento.CANCELADO)
                ));
            }

            if (opcaoApostaRepository.count() == 0) {
                List<Evento> eventos = eventoRepository.findAll(Sort.by(Sort.Direction.ASC, "id"));
                if (eventos.size() >= 5) {
                    Evento bahiaVitoria = eventos.get(0);
                    Evento flamengoPalmeiras = eventos.get(1);
                    Evento lakersCeltics = eventos.get(2);
                    Evento furiaMibr = eventos.get(3);
                    Evento djokovicAlcaraz = eventos.get(4);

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
                            new OpcaoAposta(djokovicAlcaraz, "Vitória Alcaraz", new BigDecimal("2.00"))
                    ));
                }
            }

            if (apostadorRepository.count() == 0) {
                BigDecimal saldoInicial = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
                LocalDate hojeDezoitoAnos = LocalDate.now().minusYears(18);
                apostadorRepository.saveAll(List.of(
                        new Apostador("Maria Silva", "maria.silva@email.com", LocalDate.of(1998, 5, 14), saldoInicial),
                        new Apostador("João Santos", "joao.santos@email.com", LocalDate.of(1995, 9, 22), saldoInicial),
                        new Apostador("Ana Oliveira", "ana.oliveira@email.com", LocalDate.of(2001, 2, 10), saldoInicial),
                        new Apostador("Carlos Souza", "carlos.souza@email.com", LocalDate.of(1990, 11, 3), saldoInicial),
                        new Apostador("Lucas Pereira", "lucas.pereira@email.com", hojeDezoitoAnos, saldoInicial)
                ));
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
                    "lucas.pereira@email.com"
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
        };
    }
}
