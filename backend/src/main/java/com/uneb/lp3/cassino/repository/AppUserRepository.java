package com.uneb.lp3.cassino.repository;

import com.uneb.lp3.cassino.model.AppUser;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AppUserRepository extends JpaRepository<AppUser, Long> {

    Optional<AppUser> findByUsernameIgnoreCase(String username);

    boolean existsByUsernameIgnoreCase(String username);

    boolean existsByApostadorId(Long apostadorId);

    Optional<AppUser> findByApostadorId(Long apostadorId);

    @Query("select u from AppUser u left join fetch u.apostador where lower(u.username) = lower(:username)")
    Optional<AppUser> buscarPorUsernameComApostador(@Param("username") String username);
}
