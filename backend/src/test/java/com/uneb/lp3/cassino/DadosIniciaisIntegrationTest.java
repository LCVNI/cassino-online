package com.uneb.lp3.cassino;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;

import com.uneb.lp3.cassino.enums.StatusEvento;
import com.uneb.lp3.cassino.model.Apostador;
import com.uneb.lp3.cassino.model.Evento;
import com.uneb.lp3.cassino.model.OpcaoAposta;
import com.uneb.lp3.cassino.repository.ApostadorRepository;
import com.uneb.lp3.cassino.repository.EventoRepository;
import com.uneb.lp3.cassino.repository.OpcaoApostaRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Sort;

@SpringBootTest
class DadosIniciaisIntegrationTest {

    @Autowired
    private EventoRepository eventoRepository;

    @Autowired
    private OpcaoApostaRepository opcaoApostaRepository;

    @Autowired
    private ApostadorRepository apostadorRepository;

    @Autowired
    @Qualifier("initDatabase")
    private CommandLineRunner initDatabase;

    @Test
    void devePopularDadosIniciaisDeEventosOpcoesEApostadoresSemDuplicarNaReexecucao() throws Exception {
        List<Evento> eventos = eventoRepository.findAll(Sort.by(Sort.Direction.ASC, "id"));
        assertThat(eventos).hasSize(6);
        assertThat(eventos).extracting(Evento::getId).containsExactly(1L, 2L, 3L, 4L, 5L, 6L);
        assertThat(eventos.get(0).getStatus()).isEqualTo(StatusEvento.ABERTO);
        assertThat(eventos.get(4).getStatus()).isEqualTo(StatusEvento.ENCERRADO);
        assertThat(eventos.get(5).getStatus()).isEqualTo(StatusEvento.CANCELADO);

        List<OpcaoAposta> todasOpcoes = opcaoApostaRepository.findAll(Sort.by(Sort.Direction.ASC, "id"));
        assertThat(todasOpcoes).hasSizeGreaterThanOrEqualTo(5);

        List<OpcaoAposta> opcoesEvento1 = opcaoApostaRepository.findByEventoIdOrderByIdAsc(1L);
        assertThat(opcoesEvento1).isNotEmpty();

        List<OpcaoAposta> opcoesEvento5 = opcaoApostaRepository.findByEventoIdOrderByIdAsc(5L);
        assertThat(opcoesEvento5).isNotEmpty();

        List<Apostador> apostadores = apostadorRepository.findAll(Sort.by(Sort.Direction.ASC, "id"));
        assertThat(apostadores).hasSizeGreaterThanOrEqualTo(5);
        assertThat(apostadores).allSatisfy(apostador ->
                assertThat(apostador.getSaldo()).isEqualByComparingTo(BigDecimal.ZERO));

        LocalDate hoje18Anos = LocalDate.now().minusYears(18);
        assertThat(apostadores)
                .anyMatch(apostador -> hoje18Anos.equals(apostador.getDataNascimento()));

        long totalEventosAntes = eventoRepository.count();
        long totalOpcoesAntes = opcaoApostaRepository.count();
        long totalApostadoresAntes = apostadorRepository.count();

        assertDoesNotThrow(() -> initDatabase.run());

        assertThat(eventoRepository.count()).isEqualTo(totalEventosAntes);
        assertThat(opcaoApostaRepository.count()).isEqualTo(totalOpcoesAntes);
        assertThat(apostadorRepository.count()).isEqualTo(totalApostadoresAntes);
    }
}
