package com.uneb.lp3.cassino.repository;

import com.uneb.lp3.cassino.enums.StatusAposta;
import com.uneb.lp3.cassino.model.ApostaSelecao;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ApostaSelecaoRepository extends JpaRepository<ApostaSelecao, Long> {

    boolean existsByOpcaoApostaId(Long opcaoApostaId);

    @Query("""
            select s from ApostaSelecao s
            join fetch s.opcaoAposta o
            join fetch o.evento
            where s.aposta.id in :apostaIds
            order by s.aposta.id asc, s.id asc
            """)
    List<ApostaSelecao> buscarPorApostaIdsComDetalhes(@Param("apostaIds") List<Long> apostaIds);

    @Query("""
            select s from ApostaSelecao s
            where s.opcaoAposta.evento.id = :eventoId
              and s.status = :status
            order by s.aposta.id asc, s.id asc
            """)
    List<ApostaSelecao> buscarPorEventoEStatus(
            @Param("eventoId") Long eventoId,
            @Param("status") StatusAposta status);
}
