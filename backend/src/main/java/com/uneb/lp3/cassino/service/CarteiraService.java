package com.uneb.lp3.cassino.service;

import com.uneb.lp3.cassino.dto.DepositoRequestDTO;
import com.uneb.lp3.cassino.dto.PageDTO;
import com.uneb.lp3.cassino.dto.TransacaoResponseDTO;
import com.uneb.lp3.cassino.dto.mapper.TransacaoMapper;
import com.uneb.lp3.cassino.enums.TipoTransacao;
import com.uneb.lp3.cassino.exception.DadoInvalidoException;
import com.uneb.lp3.cassino.exception.RegistroNaoEncontradoException;
import com.uneb.lp3.cassino.exception.RegraNegocioException;
import com.uneb.lp3.cassino.exception.SaldoInsuficienteException;
import com.uneb.lp3.cassino.model.Apostador;
import com.uneb.lp3.cassino.model.Transacao;
import com.uneb.lp3.cassino.repository.ApostadorRepository;
import com.uneb.lp3.cassino.repository.TransacaoRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CarteiraService {

    public static final BigDecimal LIMITE_MAXIMO_DEPOSITO = new BigDecimal("10000.00");

    private final ApostadorRepository apostadorRepository;
    private final TransacaoRepository transacaoRepository;
    private final TransacaoMapper transacaoMapper;
    private final Clock clock;

    @Autowired
    public CarteiraService(
            ApostadorRepository apostadorRepository,
            TransacaoRepository transacaoRepository,
            TransacaoMapper transacaoMapper) {
        this(apostadorRepository, transacaoRepository, transacaoMapper, Clock.systemDefaultZone());
    }

    CarteiraService(
            ApostadorRepository apostadorRepository,
            TransacaoRepository transacaoRepository,
            TransacaoMapper transacaoMapper,
            Clock clock) {
        this.apostadorRepository = apostadorRepository;
        this.transacaoRepository = transacaoRepository;
        this.transacaoMapper = transacaoMapper;
        this.clock = clock;
    }

    /**
     * Registra uma transação financeira na carteira de um apostador pelo seu identificador (UC16).
     * RF06: atualização atômica do saldo e histórico; RN02: nunca permite saldo negativo.
     *
     * @param apostadorId identificador do apostador
     * @param tipo tipo da movimentação financeira
     * @param valor valor positivo da transação
     * @param apostaId identificador opcional da aposta associada
     * @return transação persistida com o saldo resultante
     * @throws RegistroNaoEncontradoException se não existir apostador com o id informado
     * @throws DadoInvalidoException se parâmetros obrigatórios forem nulos ou valor não positivo
     * @throws SaldoInsuficienteException se o débito resultar em saldo negativo
     */
    @Transactional
    public Transacao registrarTransacao(Long apostadorId, TipoTransacao tipo, BigDecimal valor, Long apostaId) {
        Apostador apostador = apostadorRepository.findById(apostadorId)
                .orElseThrow(() -> new RegistroNaoEncontradoException(apostadorId));
        return registrarTransacaoInterno(apostador, tipo, valor, apostaId);
    }

    /**
     * Registra uma transação financeira na carteira de uma instância gerenciada de apostador (UC16).
     * RF06: débito/crédito e gravação da {@link Transacao} na mesma transação de banco;
     * RN02: bloqueia débito que deixe saldo negativo; RNF10: valores monetários com escala 2.
     *
     * @param apostador entidade do apostador
     * @param tipo tipo da movimentação financeira
     * @param valor valor positivo da transação
     * @param apostaId identificador opcional da aposta associada
     * @return transação persistida com o saldo resultante
     * @throws DadoInvalidoException se apostador, tipo ou valor forem inválidos
     * @throws SaldoInsuficienteException se o débito resultar em saldo negativo
     */
    @Transactional
    public Transacao registrarTransacao(Apostador apostador, TipoTransacao tipo, BigDecimal valor, Long apostaId) {
        return registrarTransacaoInterno(apostador, tipo, valor, apostaId);
    }

    /**
     * Realiza um depósito de créditos fictícios na carteira do apostador (UC09).
     * RF06: crédito em carteira; RNF03: valida valor positivo (400) e limite máximo por depósito de R$ 10.000,00 (409).
     *
     * @param apostadorId identificador do apostador
     * @param dto dados validados do depósito
     * @return DTO da transação de depósito registrada
     * @throws RegistroNaoEncontradoException se o apostador não existir
     * @throws DadoInvalidoException se o valor for nulo ou menor/igual a zero
     * @throws RegraNegocioException se o valor exceder o limite máximo de R$ 10.000,00
     */
    @Transactional
    public TransacaoResponseDTO depositar(Long apostadorId, DepositoRequestDTO dto) {
        if (dto == null || dto.valor() == null || dto.valor().compareTo(BigDecimal.ZERO) <= 0) {
            throw new DadoInvalidoException("O valor do depósito deve ser maior que zero");
        }

        BigDecimal valorNormalizado = dto.valor().setScale(2, RoundingMode.HALF_UP);
        if (valorNormalizado.compareTo(BigDecimal.ZERO) <= 0) {
            throw new DadoInvalidoException("O valor do depósito deve ser maior que zero");
        }

        if (dto.valor().compareTo(LIMITE_MAXIMO_DEPOSITO) > 0) {
            throw new RegraNegocioException("O valor máximo por depósito é de R$ 10.000,00");
        }

        Transacao transacao = registrarTransacao(apostadorId, TipoTransacao.DEPOSITO, valorNormalizado, null);
        return transacaoMapper.toDTO(transacao);
    }

    /**
     * Lista o extrato paginado de transações de um apostador com filtros opcionais por tipo e período (UC10).
     * RF06: consulta ao extrato da carteira; RNF14: filtros e ordenação executados no banco de dados.
     *
     * @param apostadorId identificador do apostador
     * @param tipo filtro opcional por tipo de transação
     * @param inicio data inicial opcional (inclusiva)
     * @param fim data final opcional (inclusiva)
     * @param page número da página (base zero)
     * @param size quantidade máxima de elementos por página
     * @return página com as transações ordenadas da mais recente para a mais antiga
     * @throws DadoInvalidoException se {@code inicio} for posterior a {@code fim}
     * @throws RegistroNaoEncontradoException se o apostador não existir
     */
    @Transactional(readOnly = true)
    public PageDTO<TransacaoResponseDTO> listarExtrato(
            Long apostadorId,
            TipoTransacao tipo,
            LocalDate inicio,
            LocalDate fim,
            int page,
            int size) {
        if (inicio != null && fim != null && inicio.isAfter(fim)) {
            throw new DadoInvalidoException("A data de início não pode ser posterior à data de fim");
        }

        if (!apostadorRepository.existsById(apostadorId)) {
            throw new RegistroNaoEncontradoException(apostadorId);
        }

        LocalDateTime inicioDt = inicio != null ? inicio.atStartOfDay() : null;
        LocalDateTime fimExclusivoDt = fim != null ? fim.plusDays(1).atStartOfDay() : null;
        Pageable pageable = PageRequest.of(
                page,
                size,
                Sort.by(Sort.Order.desc("dataHora"), Sort.Order.desc("id"))
        );

        Page<Transacao> pagina = transacaoRepository.buscarExtrato(
                apostadorId,
                tipo,
                inicioDt,
                fimExclusivoDt,
                pageable
        );

        List<TransacaoResponseDTO> conteudo = pagina.getContent().stream()
                .map(transacaoMapper::toDTO)
                .toList();
        return new PageDTO<>(conteudo, pagina.getTotalElements(), pagina.getTotalPages());
    }

    private Transacao registrarTransacaoInterno(
            Apostador apostador,
            TipoTransacao tipo,
            BigDecimal valor,
            Long apostaId) {
        if (apostador == null) {
            throw new DadoInvalidoException("O apostador é obrigatório para registrar a transação");
        }
        if (tipo == null) {
            throw new DadoInvalidoException("O tipo da transação é obrigatório");
        }
        if (valor == null) {
            throw new DadoInvalidoException("O valor da transação é obrigatório");
        }

        BigDecimal valorNormalizado = valor.setScale(2, RoundingMode.HALF_UP);
        if (valorNormalizado.compareTo(BigDecimal.ZERO) <= 0) {
            throw new DadoInvalidoException("O valor da transação deve ser maior que zero");
        }

        BigDecimal saldoAtual = apostador.getSaldo() != null
                ? apostador.getSaldo().setScale(2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

        BigDecimal novoSaldo;
        if (tipo == TipoTransacao.APOSTA) {
            novoSaldo = saldoAtual.subtract(valorNormalizado);
            if (novoSaldo.compareTo(BigDecimal.ZERO) < 0) {
                throw new SaldoInsuficienteException("Saldo insuficiente para realizar a operação");
            }
        } else {
            novoSaldo = saldoAtual.add(valorNormalizado);
        }

        apostador.setSaldo(novoSaldo);
        apostadorRepository.save(apostador);

        Transacao transacao = new Transacao(
                apostador,
                apostaId,
                tipo,
                valorNormalizado,
                novoSaldo,
                LocalDateTime.now(clock)
        );
        return transacaoRepository.save(transacao);
    }
}
