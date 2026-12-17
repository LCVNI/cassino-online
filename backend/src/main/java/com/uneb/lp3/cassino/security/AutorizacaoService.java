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
        if (apostadorId == null
                || authentication == null
                || !authentication.isAuthenticated()
                || authentication instanceof AnonymousAuthenticationToken) {
            return false;
        }

        Long idAutenticado = null;
        if (authentication.getPrincipal() instanceof AppUserPrincipal principal) {
            idAutenticado = principal.getApostadorId();
        } else if (authentication.getName() != null) {
            idAutenticado = appUserRepository.buscarPorUsernameComApostador(authentication.getName().trim())
                    .map(user -> user.getApostador() != null ? user.getApostador().getId() : null)
                    .orElse(null);
        }

        return apostadorId.equals(idAutenticado);
    }
}
