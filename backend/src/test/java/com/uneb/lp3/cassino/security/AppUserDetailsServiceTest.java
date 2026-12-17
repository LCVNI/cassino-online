package com.uneb.lp3.cassino.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.uneb.lp3.cassino.enums.Role;
import com.uneb.lp3.cassino.model.Apostador;
import com.uneb.lp3.cassino.model.AppUser;
import com.uneb.lp3.cassino.repository.AppUserRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

@ExtendWith(MockitoExtension.class)
class AppUserDetailsServiceTest {

    @Mock
    private AppUserRepository appUserRepository;

    private AppUserDetailsService appUserDetailsService;

    @BeforeEach
    void configurar() {
        appUserDetailsService = new AppUserDetailsService(appUserRepository);
    }

    @Test
    void deveCarregarUsuarioComApostadorIdVinculado() {
        Apostador apostador = new Apostador(
                "Maria Silva",
                "maria.silva@email.com",
                LocalDate.of(1998, 5, 14),
                BigDecimal.ZERO);
        apostador.setId(1L);

        AppUser usuario = new AppUser("maria.silva@email.com", "$2a$10$hashUser", Role.USER, apostador);
        usuario.setId(2L);

        when(appUserRepository.buscarPorUsernameComApostador("maria.silva@email.com"))
                .thenReturn(Optional.of(usuario));

        UserDetails details = appUserDetailsService.loadUserByUsername("maria.silva@email.com");

        assertThat(details).isInstanceOf(AppUserPrincipal.class);
        AppUserPrincipal principal = (AppUserPrincipal) details;
        assertThat(principal.getId()).isEqualTo(2L);
        assertThat(principal.getUsername()).isEqualTo("maria.silva@email.com");
        assertThat(principal.getPassword()).isEqualTo("$2a$10$hashUser");
        assertThat(principal.getRole()).isEqualTo(Role.USER);
        assertThat(principal.getApostadorId()).isEqualTo(1L);
        assertThat(principal.getAuthorities())
                .extracting(GrantedAuthority::getAuthority)
                .containsExactly("ROLE_USER");
        assertThat(principal.isAccountNonExpired()).isTrue();
        assertThat(principal.isAccountNonLocked()).isTrue();
        assertThat(principal.isCredentialsNonExpired()).isTrue();
        assertThat(principal.isEnabled()).isTrue();
    }

    @Test
    void deveCarregarAdminComApostadorIdNulo() {
        AppUser admin = new AppUser("admin", "$2a$10$hashAdmin", Role.ADMIN, null);
        admin.setId(1L);

        when(appUserRepository.buscarPorUsernameComApostador("admin")).thenReturn(Optional.of(admin));

        UserDetails details = appUserDetailsService.loadUserByUsername("admin");

        assertThat(details).isInstanceOf(AppUserPrincipal.class);
        AppUserPrincipal principal = (AppUserPrincipal) details;
        assertThat(principal.getId()).isEqualTo(1L);
        assertThat(principal.getUsername()).isEqualTo("admin");
        assertThat(principal.getRole()).isEqualTo(Role.ADMIN);
        assertThat(principal.getApostadorId()).isNull();
        assertThat(principal.getAuthorities())
                .extracting(GrantedAuthority::getAuthority)
                .containsExactly("ROLE_ADMIN");
    }

    @Test
    void deveFazerTrimDoUsernameAntesDeConsultarRepositorio() {
        AppUser admin = new AppUser("admin", "$2a$10$hashAdmin", Role.ADMIN, null);
        admin.setId(1L);

        when(appUserRepository.buscarPorUsernameComApostador("admin")).thenReturn(Optional.of(admin));

        UserDetails details = appUserDetailsService.loadUserByUsername("  admin  ");

        verify(appUserRepository).buscarPorUsernameComApostador("admin");
        assertThat(details.getUsername()).isEqualTo("admin");
    }

    @Test
    void deveLancarUsernameNotFoundExceptionQuandoUsuarioNaoExistir() {
        when(appUserRepository.buscarPorUsernameComApostador("inexistente")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> appUserDetailsService.loadUserByUsername("inexistente"))
                .isInstanceOf(UsernameNotFoundException.class)
                .hasMessage("Usuário não encontrado: inexistente");
    }

    @Test
    void deveLancarUsernameNotFoundExceptionQuandoUsernameForNulo() {
        when(appUserRepository.buscarPorUsernameComApostador("")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> appUserDetailsService.loadUserByUsername(null))
                .isInstanceOf(UsernameNotFoundException.class);

        verify(appUserRepository).buscarPorUsernameComApostador("");
    }
}
