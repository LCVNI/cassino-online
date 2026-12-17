package com.uneb.lp3.cassino.repository;

import com.uneb.lp3.cassino.model.Apostador;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ApostadorRepository extends JpaRepository<Apostador, Long> {

    Page<Apostador> findByNomeContainingIgnoreCase(String nome, Pageable pageable);

    boolean existsByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCaseAndIdNot(String email, Long id);
}
