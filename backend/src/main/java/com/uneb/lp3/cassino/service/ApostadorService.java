package com.uneb.lp3.cassino.service;

import com.uneb.lp3.cassino.dto.ApostadorRequestDTO;
import com.uneb.lp3.cassino.dto.ApostadorResponseDTO;
import com.uneb.lp3.cassino.dto.LimiteDiarioRequestDTO;
import com.uneb.lp3.cassino.dto.LimiteDiarioResumoResponseDTO;
import com.uneb.lp3.cassino.dto.PageDTO;
import com.uneb.lp3.cassino.dto.mapper.ApostadorMapper;
import com.uneb.lp3.cassino.exception.DadoInvalidoException;
import com.uneb.lp3.cassino.exception.RegistroNaoEncontradoException;
import com.uneb.lp3.cassino.exception.RegraNegocioException;
import com.uneb.lp3.cassino.model.Apostador;
import com.uneb.lp3.cassino.repository.ApostaRepository;
import com.uneb.lp3.cassino.repository.ApostadorRepository;
import com.uneb.lp3.cassino.repository.AppUserRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.Period;
import java.util.List;
import java.util.Locale;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ApostadorService {

    private static final BigDecimal MAX_LIMITE_DIARIO = new BigDecimal("9999999999.99");

    private final ApostadorRepository apostadorRepository;
    private final ApostadorMapper apostadorMapper;
    private final VerificadorDependenciasApostador verificadorDependenciasApostador;
    private final AppUserRepository appUserRepository;
    private final ApostaRepository apostaRepository;
    private final Clock clock;

    public ApostadorService(
            ApostadorRepository apostadorRepository,
            ApostadorMapper apostadorMapper,
            VerificadorDependenciasApostador verificadorDependenciasApostador) {
        this(apostadorRepository, apostadorMapper, verificadorDependenciasApostador, null, null,
                Clock.systemDefaultZone());
    }

    public ApostadorService(
            ApostadorRepository apostadorRepository,
            ApostadorMapper apostadorMapper,
            VerificadorDependenciasApostador verificadorDependenciasApostador,
            AppUserRepository appUserRepository) {
        this(apostadorRepository, apostadorMapper, verificadorDependenciasApostador, appUserRepository, null,
                Clock.systemDefaultZone());
    }

    @Autowired
    public ApostadorService(
            ApostadorRepository apostadorRepository,
            ApostadorMapper apostadorMapper,
            VerificadorDependenciasApostador verificadorDependenciasApostador,
            AppUserRepository appUserRepository,
            ApostaRepository apostaRepository) {
        this(apostadorRepository, apostadorMapper, verificadorDependenciasApostador, appUserRepository,
                apostaRepository, Clock.systemDefaultZone());
    }

    ApostadorService(
            ApostadorRepository apostadorRepository,
            ApostadorMapper apostadorMapper,
            VerificadorDependenciasApostador verificadorDependenciasApostador,
            Clock clock) {
        this(apostadorRepository, apostadorMapper, verificadorDependenciasApostador, null, null, clock);
    }

    ApostadorService(
            ApostadorRepository apostadorRepository,
            ApostadorMapper apostadorMapper,
            VerificadorDependenciasApostador verificadorDependenciasApostador,
            AppUserRepository appUserRepository,
            Clock clock) {
        this(apostadorRepository, apostadorMapper, verificadorDependenciasApostador, appUserRepository, null, clock);
    }

    ApostadorService(
            ApostadorRepository apostadorRepository,
            ApostadorMapper apostadorMapper,
            VerificadorDependenciasApostador verificadorDependenciasApostador,
            AppUserRepository appUserRepository,
            ApostaRepository apostaRepository,
            Clock clock) {
        this.apostadorRepository = apostadorRepository;
        this.apostadorMapper = apostadorMapper;
        this.verificadorDependenciasApostador = verificadorDependenciasApostador;
        this.appUserRepository = appUserRepository;
        this.apostaRepository = apostaRepository;
        this.clock = clock;
    }

    /**
     * Lista apostadores de forma paginada com filtro opcional por nome no banco de dados (UC03).
     * RF03: consulta de apostadores; RNF03: lógica de negócio concentrada no Service;
     * RNF14: filtro e paginação executados no banco via Spring Data JPA.
     *
     * @param nome filtro opcional por trecho do nome (case-insensitive)
     * @param page número da página (base zero)
     * @param size quantidade máxima de elementos por página
     * @return página contendo a lista de apostadores convertidos em DTO e metadados de paginação
     */
    @Transactional(readOnly = true)
    public PageDTO<ApostadorResponseDTO> listar(String nome, int page, int size) {
        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.ASC, "id"));
        String nomeNormalizado = (nome == null || nome.trim().isEmpty()) ? null : nome.trim();

        Page<Apostador> pagina;
        if (nomeNormalizado != null) {
            pagina = apostadorRepository.findByNomeContainingIgnoreCase(nomeNormalizado, pageable);
        } else {
            pagina = apostadorRepository.findAll(pageable);
        }

        List<ApostadorResponseDTO> conteudo = pagina.getContent().stream()
                .map(apostadorMapper::toDTO)
                .toList();
        return new PageDTO<>(conteudo, pagina.getTotalElements(), pagina.getTotalPages());
    }

    /**
     * Busca um apostador pelo seu identificador único (UC03).
     * RF03: consulta individual de apostador; RNF03: lança exceção de domínio quando não encontrado.
     *
     * @param id identificador do apostador
     * @return DTO com os dados do apostador encontrado
     * @throws RegistroNaoEncontradoException se não existir apostador com o id informado
     */
    @Transactional(readOnly = true)
    public ApostadorResponseDTO buscarPorId(Long id) {
        return apostadorRepository.findById(id)
                .map(apostadorMapper::toDTO)
                .orElseThrow(() -> new RegistroNaoEncontradoException(id));
    }

    /**
     * Cadastra um novo apostador com saldo inicial 0,00 controlado pelo sistema (UC02/UC03).
     * RF03: cadastro de apostadores; RN01: exige idade maior ou igual a 18 anos;
     * RNF03: garante unicidade de e-mail; RNF27: ignora saldo/id/versao externos e define saldo inicial 0,00.
     *
     * @param dto dados de entrada validados do apostador
     * @return DTO do apostador persistido
     * @throws RegraNegocioException se o apostador for menor de 18 anos ou se o e-mail já estiver cadastrado
     */
    @Transactional
    public ApostadorResponseDTO criar(ApostadorRequestDTO dto) {
        validarMaioridade(dto.dataNascimento());
        String emailNormalizado = normalizarEmail(dto.email());

        if (apostadorRepository.existsByEmailIgnoreCase(emailNormalizado)) {
            throw new RegraNegocioException("E-mail já cadastrado");
        }

        Apostador apostador = apostadorMapper.toEntity(dto);
        Apostador salvo = apostadorRepository.save(apostador);
        return apostadorMapper.toDTO(salvo);
    }

    /**
     * Atualiza os dados cadastrais editáveis de um apostador existente (UC03).
     * RF03: edição de apostador; RN01: exige idade maior ou igual a 18 anos;
     * RNF03: valida existência (404) e unicidade de e-mail (409);
     * RNF27: atualiza apenas nome, email e dataNascimento, preservando id, saldo e versao.
     *
     * @param id identificador do apostador a atualizar
     * @param dto novos dados validados do apostador
     * @return DTO do apostador atualizado
     * @throws RegistroNaoEncontradoException se não existir apostador com o id informado
     * @throws RegraNegocioException se a idade for menor que 18 anos ou o e-mail pertencer a outro apostador
     */
    @Transactional
    public ApostadorResponseDTO atualizar(Long id, ApostadorRequestDTO dto) {
        Apostador apostador = apostadorRepository.findById(id)
                .orElseThrow(() -> new RegistroNaoEncontradoException(id));

        validarMaioridade(dto.dataNascimento());
        String emailNormalizado = normalizarEmail(dto.email());

        if (apostadorRepository.existsByEmailIgnoreCaseAndIdNot(emailNormalizado, id)) {
            throw new RegraNegocioException("E-mail já cadastrado");
        }

        apostadorMapper.atualizarEntidade(apostador, dto);
        Apostador atualizado = apostadorRepository.save(apostador);
        return apostadorMapper.toDTO(atualizado);
    }

    /**
     * Define ou remove o limite diário de apostas de um apostador (UC12).
     * RF08: quando {@code valor} é informado, limita a soma apostada no dia;
     * fluxo alternativo A1: quando {@code valor} é {@code null}, remove o limite ativo.
     *
     * @param id identificador do apostador
     * @param dto dados do limite diário (ou {@code valor == null} para remover)
     * @return DTO atualizado do apostador com o novo {@code limiteDiario}
     * @throws DadoInvalidoException se o corpo for nulo ou o valor violar precisão/positividade
     * @throws RegistroNaoEncontradoException se não existir apostador com o id informado
     */
    @Transactional
    public ApostadorResponseDTO definirLimiteDiario(Long id, LimiteDiarioRequestDTO dto) {
        if (dto == null) {
            throw new DadoInvalidoException("Os dados do limite diário são obrigatórios");
        }

        BigDecimal limiteNormalizado = null;
        if (dto.valor() != null) {
            if (dto.valor().stripTrailingZeros().scale() > 2) {
                throw new DadoInvalidoException("O limite diário deve ter no máximo 2 casas decimais");
            }
            if (dto.valor().compareTo(BigDecimal.ZERO) <= 0) {
                throw new DadoInvalidoException("O limite diário deve ser maior que zero");
            }
            if (dto.valor().compareTo(MAX_LIMITE_DIARIO) > 0) {
                throw new DadoInvalidoException("O limite diário excede o valor máximo permitido");
            }
            limiteNormalizado = dto.valor().setScale(2, RoundingMode.HALF_UP);
        }

        Apostador apostador = apostadorRepository.findById(id)
                .orElseThrow(() -> new RegistroNaoEncontradoException(id));

        apostador.setLimiteDiario(limiteNormalizado);
        Apostador atualizado = apostadorRepository.save(apostador);
        return apostadorMapper.toDTO(atualizado);
    }

    /**
     * Consulta o resumo do limite diário e do total já apostado no dia corrente (UC12 / RF08).
     *
     * @param id identificador do apostador
     * @return resumo contendo limite diário configurado, total apostado hoje e valor ainda disponível
     * @throws RegistroNaoEncontradoException se não existir apostador com o id informado
     */
    @Transactional(readOnly = true)
    public LimiteDiarioResumoResponseDTO consultarLimiteDiario(Long id) {
        Apostador apostador = apostadorRepository.findById(id)
                .orElseThrow(() -> new RegistroNaoEncontradoException(id));

        LocalDate hoje = LocalDate.now(clock);
        LocalDateTime inicioDia = hoje.atStartOfDay();
        LocalDateTime fimExclusivoDia = hoje.plusDays(1).atStartOfDay();

        BigDecimal apostadoHoje = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        if (apostaRepository != null) {
            BigDecimal soma = apostaRepository.somarValorApostadoNoPeriodo(id, inicioDia, fimExclusivoDia);
            if (soma != null) {
                apostadoHoje = soma.setScale(2, RoundingMode.HALF_UP);
            }
        }

        BigDecimal limite = apostador.getLimiteDiario() != null
                ? apostador.getLimiteDiario().setScale(2, RoundingMode.HALF_UP)
                : null;
        BigDecimal disponivel = null;
        if (limite != null) {
            disponivel = limite.subtract(apostadoHoje).max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP);
        }

        return new LimiteDiarioResumoResponseDTO(id, limite, apostadoHoje, disponivel);
    }

    /**
     * Exclui fisicamente um apostador quando não houver dependências vinculadas (UC03).
     * RF03: remoção de apostador; RNF03: valida existência (404) e bloqueia exclusão com apostas ou transações vinculadas (409).
     *
     * @param id identificador do apostador a excluir
     * @throws RegistroNaoEncontradoException se não existir apostador com o id informado
     * @throws RegraNegocioException se o apostador possuir apostas ou transações vinculadas
     */
    @Transactional
    public void excluir(Long id) {
        Apostador apostador = apostadorRepository.findById(id)
                .orElseThrow(() -> new RegistroNaoEncontradoException(id));

        if (verificadorDependenciasApostador.possuiDependencias(id)) {
            throw new RegraNegocioException(
                    "Não é possível excluir um apostador que possui apostas ou transações vinculadas");
        }

        if (appUserRepository != null) {
            appUserRepository.findByApostadorId(id).ifPresent(appUserRepository::delete);
        }

        apostadorRepository.delete(apostador);
    }

    private void validarMaioridade(LocalDate dataNascimento) {
        if (Period.between(dataNascimento, LocalDate.now(clock)).getYears() < 18) {
            throw new RegraNegocioException("É necessário ter 18 anos ou mais para se cadastrar");
        }
    }

    private String normalizarEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
