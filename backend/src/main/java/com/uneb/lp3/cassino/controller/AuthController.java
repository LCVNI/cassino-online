package com.uneb.lp3.cassino.controller;

import com.uneb.lp3.cassino.dto.ApostadorResponseDTO;
import com.uneb.lp3.cassino.dto.AuthUserResponseDTO;
import com.uneb.lp3.cassino.dto.CsrfResponseDTO;
import com.uneb.lp3.cassino.dto.RegistroRequestDTO;
import com.uneb.lp3.cassino.enums.Role;
import com.uneb.lp3.cassino.repository.AppUserRepository;
import com.uneb.lp3.cassino.security.AppUserPrincipal;
import com.uneb.lp3.cassino.service.AuthService;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AppUserRepository appUserRepository;
    private final AuthService authService;

    public AuthController(AppUserRepository appUserRepository, AuthService authService) {
        this.appUserRepository = appUserRepository;
        this.authService = authService;
    }

    @PostMapping("/registro")
    public ResponseEntity<ApostadorResponseDTO> registrar(@Valid @RequestBody RegistroRequestDTO dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(authService.registrar(dto));
    }

    @GetMapping("/csrf")
    public ResponseEntity<CsrfResponseDTO> csrf(CsrfToken csrfToken, HttpServletResponse response) {
        String token = csrfToken.getToken();
        adicionarCookieCsrf(response, token);
        return ResponseEntity.ok(new CsrfResponseDTO(
                token,
                "X-XSRF-TOKEN",
                "_csrf"
        ));
    }

    private void adicionarCookieCsrf(HttpServletResponse response, String token) {
        Cookie cookie = new Cookie("XSRF-TOKEN", token);
        cookie.setHttpOnly(false);
        cookie.setPath("/");
        response.addCookie(cookie);
    }

    @GetMapping("/me")
    public ResponseEntity<AuthUserResponseDTO> me(Authentication authentication) {
        if (authentication == null
                || !authentication.isAuthenticated()
                || authentication instanceof AnonymousAuthenticationToken) {
            return ResponseEntity.ok(new AuthUserResponseDTO(false, null, null, null));
        }

        if (authentication.getPrincipal() instanceof AppUserPrincipal principal) {
            return ResponseEntity.ok(new AuthUserResponseDTO(
                    true,
                    principal.getUsername(),
                    principal.getRole(),
                    principal.getApostadorId()
            ));
        }

        return appUserRepository.buscarPorUsernameComApostador(authentication.getName())
                .map(user -> new AuthUserResponseDTO(
                        true,
                        user.getUsername(),
                        user.getRole(),
                        user.getApostador() != null ? user.getApostador().getId() : null
                ))
                .map(ResponseEntity::ok)
                .orElseGet(() -> {
                    Role role = authentication.getAuthorities().stream()
                            .anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()))
                            ? Role.ADMIN
                            : Role.USER;
                    return ResponseEntity.ok(new AuthUserResponseDTO(true, authentication.getName(), role, null));
                });
    }
}
