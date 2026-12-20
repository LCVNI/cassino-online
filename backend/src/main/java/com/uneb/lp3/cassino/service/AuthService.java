package com.uneb.lp3.cassino.service;

import com.uneb.lp3.cassino.dto.ApostadorRequestDTO;
import com.uneb.lp3.cassino.dto.ApostadorResponseDTO;
import com.uneb.lp3.cassino.dto.AuthUserResponseDTO;
import com.uneb.lp3.cassino.dto.RegistroRequestDTO;
import com.uneb.lp3.cassino.enums.Role;
import com.uneb.lp3.cassino.exception.RegraNegocioException;
import com.uneb.lp3.cassino.model.Apostador;
import com.uneb.lp3.cassino.model.AppUser;
import com.uneb.lp3.cassino.repository.ApostadorRepository;
import com.uneb.lp3.cassino.repository.AppUserRepository;
import java.util.Locale;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private final ApostadorService apostadorService;
    private final ApostadorRepository apostadorRepository;
    private final AppUserRepository appUserRepository;
    private final PasswordEncoder passwordEncoder;

    public AuthService(
            ApostadorService apostadorService,
            ApostadorRepository apostadorRepository,
            AppUserRepository appUserRepository,
            PasswordEncoder passwordEncoder) {
        this.apostadorService = apostadorService;
        this.apostadorRepository = apostadorRepository;
        this.appUserRepository = appUserRepository;
        this.passwordEncoder = passwordEncoder;
    }

    /**
     * Realiza o cadastro público de um novo apostador e sua conta de acesso padrão ({@link Role#USER}).
     *
     * @param dto dados cadastrais e senha do novo usuário
     * @return dados do usuário criado vinculados ao apostador recém-cadastrado
     * @throws RegraNegocioException se o usuário for menor de 18 anos ou se o e-mail já estiver cadastrado
     */
    @Transactional
    public AuthUserResponseDTO registrar(RegistroRequestDTO dto) {
        String emailNormalizado = dto.email().trim().toLowerCase(Locale.ROOT);
        if (appUserRepository.existsByUsernameIgnoreCase(emailNormalizado)) {
            throw new RegraNegocioException("E-mail já cadastrado");
        }

        ApostadorResponseDTO apostadorCriado = apostadorService.criar(
                new ApostadorRequestDTO(dto.nome(), emailNormalizado, dto.dataNascimento())
        );

        Apostador apostador = apostadorRepository.getReferenceById(apostadorCriado.id());
        AppUser user = new AppUser(
                emailNormalizado,
                passwordEncoder.encode(dto.password()),
                Role.USER,
                apostador
        );
        appUserRepository.save(user);

        return new AuthUserResponseDTO(false, user.getUsername(), user.getRole(), apostadorCriado.id());
    }
}
