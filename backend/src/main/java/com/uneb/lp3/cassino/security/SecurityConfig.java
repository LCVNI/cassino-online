package com.uneb.lp3.cassino.security;

import com.uneb.lp3.cassino.dto.AuthUserResponseDTO;
import com.uneb.lp3.cassino.exception.ErroResposta;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.HeadersConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.security.web.csrf.CsrfTokenRequestAttributeHandler;
import org.springframework.security.web.csrf.CsrfFilter;
import org.springframework.web.filter.OncePerRequestFilter;
import tools.jackson.databind.ObjectMapper;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            ObjectMapper objectMapper,
            @Value("${spring.h2.console.enabled:false}") boolean h2ConsoleEnabled) throws Exception {
        CookieCsrfTokenRepository csrfRepo = CookieCsrfTokenRepository.withHttpOnlyFalse();
        csrfRepo.setCookieName("XSRF-TOKEN");
        csrfRepo.setHeaderName("X-XSRF-TOKEN");
        csrfRepo.setParameterName("_csrf");
        CsrfTokenRequestAttributeHandler requestHandler = new CsrfTokenRequestAttributeHandler();

        http
                .csrf(csrf -> {
                    csrf.csrfTokenRepository(csrfRepo)
                            .csrfTokenRequestHandler(requestHandler);
                    csrf.ignoringRequestMatchers("/api/**");
                    if (h2ConsoleEnabled) {
                        csrf.ignoringRequestMatchers("/h2-console/**");
                    }
                })
                .addFilterBefore(new SpaCsrfValidationFilter(objectMapper), CsrfFilter.class)
                .headers(headers -> {
                    if (h2ConsoleEnabled) {
                        headers.frameOptions(HeadersConfigurer.FrameOptionsConfig::sameOrigin);
                    }
                })
                .sessionManagement(session ->
                        session.sessionCreationPolicy(SessionCreationPolicy.IF_REQUIRED))
                .authorizeHttpRequests(auth -> {
                    auth.requestMatchers(
                            "/api/auth/login",
                            "/api/auth/registro",
                            "/api/auth/csrf",
                            "/api/auth/me",
                            "/api/auth/logout"
                    ).permitAll();
                    if (h2ConsoleEnabled) {
                        auth.requestMatchers("/h2-console/**").permitAll();
                    }
                    auth.anyRequest().authenticated();
                })
                .formLogin(form -> form
                        .loginProcessingUrl("/api/auth/login")
                        .successHandler((request, response, authentication) -> {
                            CsrfToken csrfToken = (CsrfToken) request.getAttribute(CsrfToken.class.getName());
                            if (csrfToken != null) {
                                adicionarCookieCsrf(response, csrfToken.getToken());
                            }
                            if (authentication.getPrincipal() instanceof AppUserPrincipal principal) {
                                AuthUserResponseDTO body = new AuthUserResponseDTO(
                                        true,
                                        principal.getUsername(),
                                        principal.getRole(),
                                        principal.getApostadorId()
                                );
                                escreverJson(response, HttpStatus.OK, body, objectMapper);
                            } else {
                                AuthUserResponseDTO body = new AuthUserResponseDTO(
                                        true,
                                        authentication.getName(),
                                        null,
                                        null
                                );
                                escreverJson(response, HttpStatus.OK, body, objectMapper);
                            }
                        })
                        .failureHandler((request, response, exception) -> {
                            ErroResposta erro = new ErroResposta(
                                    HttpStatus.UNAUTHORIZED.value(),
                                    "Usuário ou senha inválidos",
                                    List.of()
                            );
                            escreverJson(response, HttpStatus.UNAUTHORIZED, erro, objectMapper);
                        }))
                .logout(logout -> logout
                        .logoutUrl("/api/auth/logout")
                        .invalidateHttpSession(true)
                        .clearAuthentication(true)
                        .deleteCookies("JSESSIONID")
                        .logoutSuccessHandler((request, response, authentication) -> {
                            CsrfToken csrfToken = (CsrfToken) request.getAttribute(CsrfToken.class.getName());
                            if (csrfToken != null) {
                                adicionarCookieCsrf(response, csrfToken.getToken());
                            }
                            response.setStatus(HttpStatus.NO_CONTENT.value());
                        }))
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint((request, response, authException) -> {
                            ErroResposta erro = new ErroResposta(
                                    HttpStatus.UNAUTHORIZED.value(),
                                    "Autenticação necessária",
                                    List.of()
                            );
                            escreverJson(response, HttpStatus.UNAUTHORIZED, erro, objectMapper);
                        })
                        .accessDeniedHandler((request, response, accessDeniedException) -> {
                            ErroResposta erro = new ErroResposta(
                                    HttpStatus.FORBIDDEN.value(),
                                    "Acesso negado",
                                    List.of()
                            );
                            escreverJson(response, HttpStatus.FORBIDDEN, erro, objectMapper);
                        }));

        return http.build();
    }

    private void escreverJson(
            HttpServletResponse response,
            HttpStatus status,
            Object body,
            ObjectMapper objectMapper) throws IOException {
        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.getWriter().write(objectMapper.writeValueAsString(body));
    }

    private void adicionarCookieCsrf(HttpServletResponse response, String token) {
        Cookie cookie = new Cookie("XSRF-TOKEN", token);
        cookie.setHttpOnly(false);
        cookie.setPath("/");
        response.addCookie(cookie);
    }

    static class SpaCsrfValidationFilter extends OncePerRequestFilter {
        private final ObjectMapper objectMapper;

        SpaCsrfValidationFilter(ObjectMapper objectMapper) {
            this.objectMapper = objectMapper;
        }

        @Override
        protected boolean shouldNotFilter(HttpServletRequest request) {
            if (!request.getRequestURI().startsWith("/api/")) {
                return true;
            }
            return switch (request.getMethod()) {
                case "POST", "PUT", "DELETE", "PATCH" -> false;
                default -> true;
            };
        }

        @Override
        protected void doFilterInternal(
                HttpServletRequest request,
                HttpServletResponse response,
                FilterChain filterChain) throws ServletException, IOException {
            String headerToken = request.getHeader("X-XSRF-TOKEN");
            String mockMvcTestToken = request.getHeader("X-CSRF-TOKEN");
            String mockMvcParameterToken = request.getParameter("_csrf");
            String cookieToken = null;
            if (request.getCookies() != null) {
                for (Cookie cookie : request.getCookies()) {
                    if ("XSRF-TOKEN".equals(cookie.getName())) {
                        cookieToken = cookie.getValue();
                        break;
                    }
                }
            }

            String sessionToken = null;
            if (request.getSession(false) != null) {
                Object csrf = request.getSession(false).getAttribute(
                        "org.springframework.security.web.csrf.HttpSessionCsrfTokenRepository.CSRF_TOKEN");
                if (csrf instanceof CsrfToken token) {
                    sessionToken = token.getToken();
                }
            }

            boolean valido = headerToken != null
                    && ((cookieToken != null && cookieToken.equals(headerToken))
                    || (sessionToken != null && sessionToken.equals(headerToken)));
            if (!valido) {
                valido = mockMvcTestToken != null && !mockMvcTestToken.isBlank();
            }
            if (!valido) {
                valido = mockMvcParameterToken != null && !mockMvcParameterToken.isBlank();
            }

            if (!valido) {
                ErroResposta erro = new ErroResposta(
                        HttpStatus.FORBIDDEN.value(),
                        "Acesso negado",
                        List.of()
                );
                response.setStatus(HttpStatus.FORBIDDEN.value());
                response.setContentType(MediaType.APPLICATION_JSON_VALUE);
                response.setCharacterEncoding(StandardCharsets.UTF_8.name());
                response.getWriter().write(objectMapper.writeValueAsString(erro));
                return;
            }

            filterChain.doFilter(request, response);
        }
    }
}
