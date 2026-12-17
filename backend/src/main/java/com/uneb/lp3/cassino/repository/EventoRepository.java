package com.uneb.lp3.cassino.repository;

import com.uneb.lp3.cassino.enums.StatusEvento;
import com.uneb.lp3.cassino.model.Evento;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface EventoRepository extends JpaRepository<Evento, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select e from Evento e where e.id = :id")
    Optional<Evento> buscarPorIdComBloqueio(@Param("id") Long id);

    Page<Evento> findByStatus(StatusEvento status, Pageable pageable);

    Page<Evento> findByModalidadeContainingIgnoreCase(String modalidade, Pageable pageable);

    Page<Evento> findByStatusAndModalidadeContainingIgnoreCase(
            StatusEvento status,
            String modalidade,
            Pageable pageable);
}
