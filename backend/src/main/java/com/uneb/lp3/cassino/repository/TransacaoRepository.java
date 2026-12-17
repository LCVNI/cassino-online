package com.uneb.lp3.cassino.repository;

import com.uneb.lp3.cassino.enums.TipoTransacao;
import com.uneb.lp3.cassino.model.Transacao;
import java.time.LocalDateTime;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TransacaoRepository extends JpaRepository<Transacao, Long> {

    boolean existsByApostadorId(Long apostadorId);

    @Query("""
            select t from Transacao t
            where t.apostador.id = :apostadorId
              and (:tipo is null or t.tipo = :tipo)
              and (:inicio is null or t.dataHora >= :inicio)
              and (:fimExclusivo is null or t.dataHora < :fimExclusivo)
            """)
    Page<Transacao> buscarExtrato(
            @Param("apostadorId") Long apostadorId,
            @Param("tipo") TipoTransacao tipo,
            @Param("inicio") LocalDateTime inicio,
            @Param("fimExclusivo") LocalDateTime fimExclusivo,
            Pageable pageable);
}
