package com.uneb.lp3.cassino.service;

import com.uneb.lp3.cassino.dto.ApostadorRequestDTO;
import com.uneb.lp3.cassino.dto.ApostadorResponseDTO;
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
     * Realiza o autocadastro público de um novo apostador com conta de acesso USER (UC02).
     * RN01: exige idade mínima de 18 anos; RNF27: define saldo inicial 0,00 e papel USER pelo sistema.
     *
     * @param dto dados cadastrais e senha informados no formulário público
     * @return DTO do apostador criado com saldo zerado
     * @throws RegraNegocioException se menor de 18 anos ou e-mail já estiver em uso
     */
    @Transactional
    public ApostadorResponseDTO registrar(RegistroRequestDTO dto) {
        String emailNormalizado = dto.email().trim().toLowerCase(Locale.ROOT);
        if (appUserRepository.existsByUsernameIgnoreCase(emailNormalizado)) {
            throw new RegraNegocioException("E-mail já cadastrado");
        }

        ApostadorResponseDTO criado = apostadorService.criar(
                new ApostadorRequestDTO(dto.nome().trim(), emailNormalizado, dto.dataNascimento()));

        Apostador apostador = apostadorRepository.findById(criado.id())
                .orElseThrow(() -> new RegraNegocioException("Não foi possível concluir o cadastro do apostador"));

        AppUser usuario = new AppUser(
                emailNormalizado,
                passwordEncoder.encode(dto.senha()),
                Role.USER,
                apostador
        );
        appUserRepository.save(usuario);

        return criado;
    }
}
