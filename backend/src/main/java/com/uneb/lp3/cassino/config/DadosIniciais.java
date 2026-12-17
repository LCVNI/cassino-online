package com.uneb.lp3.cassino.config;

import com.uneb.lp3.cassino.enums.StatusEvento;
import com.uneb.lp3.cassino.model.Evento;
import com.uneb.lp3.cassino.repository.EventoRepository;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class DadosIniciais {

    @Bean
    public CommandLineRunner initDatabase(EventoRepository repository) {
        return args -> {
            if (repository.count() == 0) {
                LocalDateTime agora = LocalDateTime.now().withSecond(0).withNano(0);
                repository.saveAll(List.of(
                        new Evento("Bahia x Vitória", "Futebol", agora.plusDays(2), StatusEvento.ABERTO),
                        new Evento("Flamengo x Palmeiras", "Futebol", agora.plusDays(5), StatusEvento.ABERTO),
                        new Evento("Lakers x Celtics", "Basquete", agora.plusDays(3), StatusEvento.ABERTO),
                        new Evento("FURIA x MIBR", "Esports", agora.minusHours(2), StatusEvento.ABERTO),
                        new Evento("Djokovic x Alcaraz", "Tênis", agora.minusDays(1), StatusEvento.ENCERRADO),
                        new Evento("Verstappen x Hamilton", "Automobilismo", agora.plusDays(1), StatusEvento.CANCELADO)
                ));
            }
        };
    }
}
