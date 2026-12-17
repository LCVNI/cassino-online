package com.uneb.lp3.cassino.security;

import com.uneb.lp3.cassino.model.AppUser;
import com.uneb.lp3.cassino.repository.AppUserRepository;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AppUserDetailsService implements UserDetailsService {

    private final AppUserRepository appUserRepository;

    public AppUserDetailsService(AppUserRepository appUserRepository) {
        this.appUserRepository = appUserRepository;
    }

    /**
     * Carrega um usuário cadastrado pelo username para autenticação no Spring Security (UC01).
     *
     * @param username identificador de login do usuário
     * @return principal autenticado contendo papel e vínculo opcional com apostador
     * @throws UsernameNotFoundException se o usuário não for encontrado
     */
    @Override
    @Transactional(readOnly = true)
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        String usernameNormalizado = username != null ? username.trim() : "";
        AppUser user = appUserRepository.buscarPorUsernameComApostador(usernameNormalizado)
                .orElseThrow(() -> new UsernameNotFoundException("Usuário não encontrado: " + username));

        Long apostadorId = user.getApostador() != null ? user.getApostador().getId() : null;
        return new AppUserPrincipal(
                user.getId(),
                user.getUsername(),
                user.getPassword(),
                user.getRole(),
                apostadorId
        );
    }
}
