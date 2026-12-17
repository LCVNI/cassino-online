package com.uneb.lp3.cassino.repository;

import com.uneb.lp3.cassino.dto.RankingProjecao;
import com.uneb.lp3.cassino.enums.StatusAposta;
import com.uneb.lp3.cassino.model.Aposta;
import jakarta.persistence.LockModeType;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ApostaRepository extends JpaRepository<Aposta, Long> {

    boolean existsByOpcaoApostaId(Long opcaoApostaId);

    boolean existsByApostadorId(Long apostadorId);

    @Query("""
            select a from Aposta a
            join fetch a.apostador
            join fetch a.opcaoAposta
            where a.opcaoAposta is not null
              and a.opcaoAposta.evento.id = :eventoId
              and a.status = :status
            order by a.id asc
            """)
    List<Aposta> buscarPorEventoEStatus(
            @Param("eventoId") Long eventoId,
            @Param("status") StatusAposta status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from Aposta a where a.id in :ids order by a.id asc")
    List<Aposta> buscarPorIdsComBloqueio(@Param("ids") List<Long> ids);

    @Query(value = """
            select a from Aposta a
            left join fetch a.opcaoAposta o
            left join fetch o.evento
            where a.apostador.id = :apostadorId
              and (:status is null or a.status = :status)
            """,
            countQuery = """
            select count(a) from Aposta a
            where a.apostador.id = :apostadorId
              and (:status is null or a.status = :status)
            """)
    Page<Aposta> buscarHistoricoPorApostador(
            @Param("apostadorId") Long apostadorId,
            @Param("status") StatusAposta status,
            Pageable pageable);

    @Query("""
            select coalesce(sum(a.valor), 0)
            from Aposta a
            where a.apostador.id = :apostadorId
              and a.status <> com.uneb.lp3.cassino.enums.StatusAposta.ANULADA
              and a.dataHora >= :inicio
              and a.dataHora < :fimExclusivo
            """)
    BigDecimal somarValorApostadoNoPeriodo(
            @Param("apostadorId") Long apostadorId,
            @Param("inicio") LocalDateTime inicio,
            @Param("fimExclusivo") LocalDateTime fimExclusivo);

    @Query(value = """
            select a.apostador.id as apostadorId,
                   a.apostador.nome as apostadorNome,
                   coalesce(sum(a.valor), 0) as totalApostado,
                   coalesce(sum(coalesce(a.premio, 0)), 0) as totalPremios,
                   (coalesce(sum(coalesce(a.premio, 0)), 0) - coalesce(sum(a.valor), 0)) as lucro,
                   count(a.id) as quantidadeApostas
            from Aposta a
            where a.status in (com.uneb.lp3.cassino.enums.StatusAposta.GANHA,
                               com.uneb.lp3.cassino.enums.StatusAposta.PERDIDA)
              and (:inicio is null or a.dataHora >= :inicio)
              and (:fimExclusivo is null or a.dataHora < :fimExclusivo)
            group by a.apostador.id, a.apostador.nome
            order by (coalesce(sum(coalesce(a.premio, 0)), 0) - coalesce(sum(a.valor), 0)) desc,
                     coalesce(sum(coalesce(a.premio, 0)), 0) desc,
                     a.apostador.id asc
            """,
            countQuery = """
            select count(distinct a.apostador.id)
            from Aposta a
            where a.status in (com.uneb.lp3.cassino.enums.StatusAposta.GANHA,
                               com.uneb.lp3.cassino.enums.StatusAposta.PERDIDA)
              and (:inicio is null or a.dataHora >= :inicio)
              and (:fimExclusivo is null or a.dataHora < :fimExclusivo)
            """)
    Page<RankingProjecao> buscarRanking(
            @Param("inicio") LocalDateTime inicio,
            @Param("fimExclusivo") LocalDateTime fimExclusivo,
            Pageable pageable);
}
