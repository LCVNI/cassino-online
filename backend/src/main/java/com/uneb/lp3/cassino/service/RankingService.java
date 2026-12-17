package com.uneb.lp3.cassino.service;

import com.uneb.lp3.cassino.dto.PageDTO;
import com.uneb.lp3.cassino.dto.RankingItemResponseDTO;
import com.uneb.lp3.cassino.dto.RankingProjecao;
import com.uneb.lp3.cassino.exception.DadoInvalidoException;
import com.uneb.lp3.cassino.repository.ApostaRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RankingService {

    private final ApostaRepository apostaRepository;
    private final Clock clock;

    @Autowired
    public RankingService(ApostaRepository apostaRepository) {
        this(apostaRepository, Clock.systemDefaultZone());
    }

    RankingService(ApostaRepository apostaRepository, Clock clock) {
        this.apostaRepository = apostaRepository;
        this.clock = clock;
    }

    /**
     * Consulta o ranking paginado de apostadores por lucro no período informado (UC14).
     * RF10: calcula lucro como prêmios menos valores apostados em apostas GANHA e PERDIDA;
     * RNF14: agregação e ordenação executadas no banco de dados via JPQL com GROUP BY.
     *
     * @param inicio data inicial opcional (inclusiva); quando ambos {@code inicio} e {@code fim} forem nulos, assume o mês corrente
     * @param fim data final opcional (inclusiva)
     * @param page número da página (base zero)
     * @param size quantidade máxima de registros por página
     * @return página com os itens do ranking ordenados por lucro decrescente
     * @throws DadoInvalidoException se {@code inicio} for posterior a {@code fim}
     */
    @Transactional(readOnly = true)
    public PageDTO<RankingItemResponseDTO> consultarRanking(
            LocalDate inicio,
            LocalDate fim,
            int page,
            int size) {
        if (inicio != null && fim != null && inicio.isAfter(fim)) {
            throw new DadoInvalidoException("A data de início não pode ser posterior à data de fim");
        }

        LocalDate inicioEfetivo = inicio;
        LocalDate fimEfetivo = fim;
        if (inicio == null && fim == null) {
            LocalDate hoje = LocalDate.now(clock);
            inicioEfetivo = hoje.withDayOfMonth(1);
            fimEfetivo = hoje.withDayOfMonth(hoje.lengthOfMonth());
        }

        LocalDateTime inicioDt = inicioEfetivo != null ? inicioEfetivo.atStartOfDay() : null;
        LocalDateTime fimExclusivoDt = fimEfetivo != null ? fimEfetivo.plusDays(1).atStartOfDay() : null;

        Page<RankingProjecao> pagina = apostaRepository.buscarRanking(
                inicioDt,
                fimExclusivoDt,
                PageRequest.of(page, size)
        );

        List<RankingProjecao> projecoes = pagina.getContent();
        List<RankingItemResponseDTO> itens = new ArrayList<>(projecoes.size());
        int offset = page * size;
        for (int i = 0; i < projecoes.size(); i++) {
            RankingProjecao p = projecoes.get(i);
            itens.add(new RankingItemResponseDTO(
                    offset + i + 1,
                    p.getApostadorId(),
                    p.getApostadorNome(),
                    normalizarValor(p.getTotalApostado()),
                    normalizarValor(p.getTotalPremios()),
                    normalizarValor(p.getLucro()),
                    p.getQuantidadeApostas() != null ? p.getQuantidadeApostas() : 0L
            ));
        }

        return new PageDTO<>(itens, pagina.getTotalElements(), pagina.getTotalPages());
    }

    private BigDecimal normalizarValor(BigDecimal valor) {
        return valor != null
                ? valor.setScale(2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
    }
}
