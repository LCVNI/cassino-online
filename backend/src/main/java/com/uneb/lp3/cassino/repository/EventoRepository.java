package com.uneb.lp3.cassino.repository;

import com.uneb.lp3.cassino.enums.StatusEvento;
import com.uneb.lp3.cassino.model.Evento;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EventoRepository extends JpaRepository<Evento, Long> {

    Page<Evento> findByStatus(StatusEvento status, Pageable pageable);

    Page<Evento> findByModalidadeContainingIgnoreCase(String modalidade, Pageable pageable);

    Page<Evento> findByStatusAndModalidadeContainingIgnoreCase(
            StatusEvento status,
            String modalidade,
            Pageable pageable);
}
