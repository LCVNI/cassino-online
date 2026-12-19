package com.uneb.lp3.cassino.security;

import com.uneb.lp3.cassino.repository.AppUserRepository;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component("authz")
public class AutorizacaoService {

    private final AppUserRepository appUserRepository;

    public AutorizacaoService(AppUserRepository appUserRepository) {
        this.appUserRepository = appUserRepository;
    }

    /**
     * Verifica se o usuário autenticado corresponde ao apostador informado (UC01/UC03/UC09/UC10).
     *
     * @param apostadorId identificador do apostador alvo da requisição
     * @param authentication contexto de autenticação atual
     * @return {@code true} se o usuário autenticado estiver vinculado ao {@code apostadorId}
     */
    @Transactional(readOnly = true)
    public boolean isProprioApostador(Long apostadorId, Authentication authentication) {
        if (apostadorId == null) {
            return false;
        }
        return apostadorId.equals(obterApostadorIdAutenticado(authentication));
    }

    /**
     * Obtém o identificador do apostador vinculado ao usuário autenticado na sessão atual (UC06).
     *
     * @param authentication contexto de autenticação atual
     * @return identificador do apostador vinculado, ou {@code null} se não autenticado ou sem vínculo
     */
    @Transactional(readOnly = true)
    public Long obterApostadorIdAutenticado(Authentication authentication) {
        if (authentication == null
                || !authentication.isAuthenticated()
                || authentication instanceof AnonymousAuthenticationToken) {
            return null;
        }

        if (authentication.getPrincipal() instanceof AppUserPrincipal principal) {
            return principal.getApostadorId();
        }
        if (authentication.getName() != null) {
            return appUserRepository.buscarPorUsernameComApostador(authentication.getName().trim())
                    .map(user -> user.getApostador() != null ? user.getApostador().getId() : null)
                    .orElse(null);
        }

        return null;
    }
}
