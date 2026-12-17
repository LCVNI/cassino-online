package com.uneb.lp3.cassino.service;

import com.uneb.lp3.cassino.dto.ApostaRequestDTO;
import com.uneb.lp3.cassino.dto.ApostaResponseDTO;
import com.uneb.lp3.cassino.dto.PageDTO;
import com.uneb.lp3.cassino.dto.mapper.ApostaMapper;
import com.uneb.lp3.cassino.enums.StatusAposta;
import com.uneb.lp3.cassino.enums.TipoTransacao;
import com.uneb.lp3.cassino.exception.DadoInvalidoException;
import com.uneb.lp3.cassino.exception.EventoNaoAbertoException;
import com.uneb.lp3.cassino.exception.RegistroNaoEncontradoException;
import com.uneb.lp3.cassino.exception.RegraNegocioException;
import com.uneb.lp3.cassino.model.Aposta;
import com.uneb.lp3.cassino.model.ApostaSelecao;
import com.uneb.lp3.cassino.model.Apostador;
import com.uneb.lp3.cassino.model.Evento;
import com.uneb.lp3.cassino.model.OpcaoAposta;
import com.uneb.lp3.cassino.repository.ApostaRepository;
import com.uneb.lp3.cassino.repository.ApostaSelecaoRepository;
import com.uneb.lp3.cassino.repository.ApostadorRepository;
import com.uneb.lp3.cassino.repository.EventoRepository;
import com.uneb.lp3.cassino.repository.OpcaoApostaRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ApostaService {

    private final ApostaRepository apostaRepository;
    private final ApostaSelecaoRepository apostaSelecaoRepository;
    private final ApostadorRepository apostadorRepository;
    private final OpcaoApostaRepository opcaoApostaRepository;
    private final EventoRepository eventoRepository;
    private final ValidadorApostaService validadorApostaService;
    private final CarteiraService carteiraService;
    private final ApostaMapper apostaMapper;
    private final Clock clock;

    @Autowired
    public ApostaService(
            ApostaRepository apostaRepository,
            ApostaSelecaoRepository apostaSelecaoRepository,
            ApostadorRepository apostadorRepository,
            OpcaoApostaRepository opcaoApostaRepository,
            EventoRepository eventoRepository,
            ValidadorApostaService validadorApostaService,
            CarteiraService carteiraService,
            ApostaMapper apostaMapper) {
        this(
                apostaRepository,
                apostaSelecaoRepository,
                apostadorRepository,
                opcaoApostaRepository,
                eventoRepository,
                validadorApostaService,
                carteiraService,
                apostaMapper,
                Clock.systemDefaultZone()
        );
    }

    public ApostaService(
            ApostaRepository apostaRepository,
            ApostadorRepository apostadorRepository,
            OpcaoApostaRepository opcaoApostaRepository,
            EventoRepository eventoRepository,
            ValidadorApostaService validadorApostaService,
            CarteiraService carteiraService,
            ApostaMapper apostaMapper) {
        this(
                apostaRepository,
                null,
                apostadorRepository,
                opcaoApostaRepository,
                eventoRepository,
                validadorApostaService,
                carteiraService,
                apostaMapper,
                Clock.systemDefaultZone()
        );
    }

    ApostaService(
            ApostaRepository apostaRepository,
            ApostadorRepository apostadorRepository,
            OpcaoApostaRepository opcaoApostaRepository,
            EventoRepository eventoRepository,
            ValidadorApostaService validadorApostaService,
            CarteiraService carteiraService,
            ApostaMapper apostaMapper,
            Clock clock) {
        this(
                apostaRepository,
                null,
                apostadorRepository,
                opcaoApostaRepository,
                eventoRepository,
                validadorApostaService,
                carteiraService,
                apostaMapper,
                clock
        );
    }

    ApostaService(
            ApostaRepository apostaRepository,
            ApostaSelecaoRepository apostaSelecaoRepository,
            ApostadorRepository apostadorRepository,
            OpcaoApostaRepository opcaoApostaRepository,
            EventoRepository eventoRepository,
            ValidadorApostaService validadorApostaService,
            CarteiraService carteiraService,
            ApostaMapper apostaMapper,
            Clock clock) {
        this.apostaRepository = apostaRepository;
        this.apostaSelecaoRepository = apostaSelecaoRepository;
        this.apostadorRepository = apostadorRepository;
        this.opcaoApostaRepository = opcaoApostaRepository;
        this.eventoRepository = eventoRepository;
        this.validadorApostaService = validadorApostaService;
        this.carteiraService = carteiraService;
        this.apostaMapper = apostaMapper;
        this.clock = clock;
    }

    /**
     * Registra uma aposta simples (UC06) ou múltipla (UC13) para o apostador autenticado na sessão.
     * RN02: valida e debita o saldo do apostador via UC16 gerando transação {@code APOSTA};
     * RN03: adquire bloqueio pessimista nos eventos em ordem crescente de {@code eventoId} para evitar deadlocks;
     * RN04: grava {@code oddRegistrada} com a odd vigente (ou produto das odds na múltipla), mantendo-a imutável.
     *
     * @param apostadorId identificador do apostador autenticado na sessão
     * @param dto dados da aposta solicitada (opção simples ou lista de seleções e valor)
     * @return DTO da aposta registrada com retorno potencial calculado
     * @throws DadoInvalidoException se o corpo ou parâmetros obrigatórios forem inválidos
     * @throws RegraNegocioException se o usuário não possuir apostador vinculado ou alguma regra for violada
     * @throws RegistroNaoEncontradoException se o apostador, alguma opção de aposta ou evento não existirem
     */
    @Transactional
    public ApostaResponseDTO registrar(Long apostadorId, ApostaRequestDTO dto) {
        if (dto == null) {
            throw new DadoInvalidoException("Os dados da aposta são obrigatórios");
        }
        if (apostadorId == null) {
            throw new RegraNegocioException("Apenas usuários vinculados a um apostador podem registrar apostas");
        }
        if (dto.opcaoId() == null && dto.opcaoIds() == null) {
            throw new DadoInvalidoException("A opção de aposta é obrigatória");
        }
        if (dto.opcaoId() != null && dto.opcaoIds() != null) {
            throw new DadoInvalidoException("Informe apenas uma opção simples ou uma lista de seleções");
        }

        if (dto.opcaoIds() != null) {
            return registrarMultipla(apostadorId, dto);
        }

        return registrarSimples(apostadorId, dto);
    }

    /**
     * Consulta o histórico paginado de apostas do apostador autenticado, com filtro opcional por status (UC11).
     * RNF14: paginação, ordenação e filtro executados no banco de dados; seleções carregadas em lote sem N+1.
     *
     * @param apostadorId identificador do apostador autenticado na sessão
     * @param status filtro opcional por {@link StatusAposta}
     * @param page número da página (base zero)
     * @param size quantidade máxima de elementos por página
     * @return página de {@link ApostaResponseDTO} ordenada da aposta mais recente para a mais antiga
     * @throws RegraNegocioException se o usuário autenticado não possuir apostador vinculado
     */
    @Transactional(readOnly = true)
    public PageDTO<ApostaResponseDTO> listarHistorico(
            Long apostadorId,
            StatusAposta status,
            int page,
            int size) {
        if (apostadorId == null) {
            throw new RegraNegocioException("Apenas usuários vinculados a um apostador podem consultar suas apostas");
        }

        Pageable pageable = PageRequest.of(
                page,
                size,
                Sort.by(Sort.Order.desc("dataHora"), Sort.Order.desc("id"))
        );

        Page<Aposta> pagina = apostaRepository.buscarHistoricoPorApostador(apostadorId, status, pageable);
        List<Aposta> apostas = pagina.getContent();

        if (apostas.isEmpty()) {
            return new PageDTO<>(List.of(), pagina.getTotalElements(), pagina.getTotalPages());
        }

        if (apostaSelecaoRepository == null) {
            List<ApostaResponseDTO> conteudo = apostas.stream()
                    .map(apostaMapper::toDTO)
                    .toList();
            return new PageDTO<>(conteudo, pagina.getTotalElements(), pagina.getTotalPages());
        }

        List<Long> apostaIds = apostas.stream().map(Aposta::getId).toList();
        List<ApostaSelecao> selecoes = apostaSelecaoRepository.buscarPorApostaIdsComDetalhes(apostaIds);

        Map<Long, List<ApostaSelecao>> selecoesPorAposta = new HashMap<>();
        for (ApostaSelecao selecao : selecoes) {
            Long apostaId = selecao.getAposta() != null ? selecao.getAposta().getId() : null;
            if (apostaId != null) {
                selecoesPorAposta.computeIfAbsent(apostaId, id -> new ArrayList<>()).add(selecao);
            }
        }

        List<ApostaResponseDTO> conteudo = apostas.stream()
                .map(aposta -> apostaMapper.toDTO(
                        aposta,
                        selecoesPorAposta.getOrDefault(aposta.getId(), List.of())))
                .toList();

        return new PageDTO<>(conteudo, pagina.getTotalElements(), pagina.getTotalPages());
    }

    private ApostaResponseDTO registrarSimples(Long apostadorId, ApostaRequestDTO dto) {
        Apostador apostador = apostadorRepository.findById(apostadorId)
                .orElseThrow(() -> new RegistroNaoEncontradoException(apostadorId));

        OpcaoAposta opcaoAposta = opcaoApostaRepository.findById(dto.opcaoId())
                .orElseThrow(() -> new RegistroNaoEncontradoException(dto.opcaoId()));

        Long eventoId = opcaoAposta.getEvento() != null ? opcaoAposta.getEvento().getId() : null;
        if (eventoId == null) {
            throw new EventoNaoAbertoException("Não é possível apostar em um evento que não está aberto");
        }

        // Ordem estrita Evento (pessimista) -> Apostador (@Version) para evitar deadlocks e corrida com liquidação.
        Evento eventoBloqueado = eventoRepository.buscarPorIdComBloqueio(eventoId)
                .orElseThrow(() -> new RegistroNaoEncontradoException(eventoId));
        opcaoAposta.setEvento(eventoBloqueado);

        validadorApostaService.validar(apostador, opcaoAposta, dto.valor());

        BigDecimal oddVigencia = opcaoAposta.getOdd().setScale(2, RoundingMode.HALF_UP);
        BigDecimal valorNormalizado = dto.valor().setScale(2, RoundingMode.HALF_UP);

        Aposta aposta = new Aposta(
                apostador,
                opcaoAposta,
                valorNormalizado,
                oddVigencia,
                null,
                StatusAposta.PENDENTE,
                LocalDateTime.now(clock)
        );
        Aposta apostaSalva = apostaRepository.save(aposta);

        carteiraService.registrarTransacao(apostador, TipoTransacao.APOSTA, valorNormalizado, apostaSalva.getId());

        return apostaMapper.toDTO(apostaSalva);
    }

    private ApostaResponseDTO registrarMultipla(Long apostadorId, ApostaRequestDTO dto) {
        List<Long> opcaoIds = dto.opcaoIds();
        if (opcaoIds.size() < 2) {
            throw new DadoInvalidoException("A aposta múltipla exige pelo menos duas seleções");
        }
        for (Long opcaoId : opcaoIds) {
            if (opcaoId == null) {
                throw new DadoInvalidoException("O identificador da opção de aposta é obrigatório");
            }
            if (opcaoId <= 0) {
                throw new DadoInvalidoException("O identificador da opção de aposta deve ser positivo");
            }
        }

        Apostador apostador = apostadorRepository.findById(apostadorId)
                .orElseThrow(() -> new RegistroNaoEncontradoException(apostadorId));

        List<Long> distinctOpcaoIds = opcaoIds.stream().distinct().toList();
        Map<Long, OpcaoAposta> mapaOpcoes = opcaoApostaRepository.findAllById(distinctOpcaoIds).stream()
                .collect(Collectors.toMap(OpcaoAposta::getId, Function.identity()));

        // Preserva ocorrências duplicadas para que [1, 1] falhe como mesmo evento (409) na validação seguinte.
        List<OpcaoAposta> opcoesResolvidas = new ArrayList<>(opcaoIds.size());
        for (Long opcaoId : opcaoIds) {
            OpcaoAposta opcao = mapaOpcoes.get(opcaoId);
            if (opcao == null) {
                throw new RegistroNaoEncontradoException(opcaoId);
            }
            opcoesResolvidas.add(opcao);
        }

        Set<Long> eventoIdsVistos = new HashSet<>();
        for (OpcaoAposta opcao : opcoesResolvidas) {
            Long eventoId = opcao.getEvento() != null ? opcao.getEvento().getId() : null;
            if (eventoId == null) {
                throw new EventoNaoAbertoException("Não é possível apostar em um evento que não está aberto");
            }
            if (!eventoIdsVistos.add(eventoId)) {
                throw new RegraNegocioException("Não é possível selecionar mais de uma opção do mesmo evento");
            }
        }

        // Bloqueia eventos em ordem crescente de ID para prevenir deadlocks entre múltiplas concorrentes.
        List<Long> eventoIdsOrdenados = eventoIdsVistos.stream().sorted().toList();
        Map<Long, Evento> eventosBloqueados = new HashMap<>();
        for (Long eventoId : eventoIdsOrdenados) {
            Evento eventoBloqueado = eventoRepository.buscarPorIdComBloqueio(eventoId)
                    .orElseThrow(() -> new RegistroNaoEncontradoException(eventoId));
            eventosBloqueados.put(eventoId, eventoBloqueado);
        }

        for (OpcaoAposta opcao : opcoesResolvidas) {
            Long eventoId = opcao.getEvento().getId();
            opcao.setEvento(eventosBloqueados.get(eventoId));
        }

        validadorApostaService.validarMultipla(apostador, opcoesResolvidas, dto.valor());

        BigDecimal oddTotal = opcoesResolvidas.stream()
                .map(o -> o.getOdd().setScale(2, RoundingMode.HALF_UP))
                .reduce(BigDecimal.ONE, BigDecimal::multiply)
                .setScale(2, RoundingMode.HALF_UP);
        BigDecimal valorNormalizado = dto.valor().setScale(2, RoundingMode.HALF_UP);

        Aposta aposta = new Aposta(
                apostador,
                null,
                valorNormalizado,
                oddTotal,
                null,
                StatusAposta.PENDENTE,
                LocalDateTime.now(clock)
        );
        for (OpcaoAposta opcao : opcoesResolvidas) {
            BigDecimal oddSelecao = opcao.getOdd().setScale(2, RoundingMode.HALF_UP);
            aposta.adicionarSelecao(new ApostaSelecao(aposta, opcao, oddSelecao, StatusAposta.PENDENTE));
        }

        Aposta apostaSalva = apostaRepository.save(aposta);

        carteiraService.registrarTransacao(apostador, TipoTransacao.APOSTA, valorNormalizado, apostaSalva.getId());

        return apostaMapper.toDTO(apostaSalva);
    }
}
