package com.uneb.lp3.cassino.repository;

import com.uneb.lp3.cassino.model.OpcaoAposta;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OpcaoApostaRepository extends JpaRepository<OpcaoAposta, Long> {

    List<OpcaoAposta> findByEventoIdOrderByIdAsc(Long eventoId);

    boolean existsByEventoIdAndDescricaoIgnoreCase(Long eventoId, String descricao);

    boolean existsByEventoIdAndDescricaoIgnoreCaseAndIdNot(Long eventoId, String descricao, Long id);
}
