package com.uneb.lp3.cassino.service;

import com.uneb.lp3.cassino.enums.StatusEvento;
import com.uneb.lp3.cassino.exception.DadoInvalidoException;
import com.uneb.lp3.cassino.exception.EventoNaoAbertoException;
import com.uneb.lp3.cassino.exception.LimiteDiarioExcedidoException;
import com.uneb.lp3.cassino.exception.RegraNegocioException;
import com.uneb.lp3.cassino.exception.SaldoInsuficienteException;
import com.uneb.lp3.cassino.model.Apostador;
import com.uneb.lp3.cassino.model.Evento;
import com.uneb.lp3.cassino.model.OpcaoAposta;
import com.uneb.lp3.cassino.repository.ApostaRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

@Service
public class ValidadorApostaService {

    public static final BigDecimal VALOR_MINIMO_APOSTA = new BigDecimal("1.00");
    public static final BigDecimal VALOR_MAXIMO_APOSTA = new BigDecimal("1000.00");
    public static final BigDecimal MAX_VALOR_DECIMAL_12_2 = new BigDecimal("9999999999.99");

    private final ApostaRepository apostaRepository;
    private final Clock clock;

    @Autowired
    public ValidadorApostaService(ApostaRepository apostaRepository) {
        this(apostaRepository, Clock.systemDefaultZone());
    }

    public ValidadorApostaService() {
        this((ApostaRepository) null, Clock.systemDefaultZone());
    }

    ValidadorApostaService(Clock clock) {
        this(null, clock);
    }

    ValidadorApostaService(ApostaRepository apostaRepository, Clock clock) {
        this.apostaRepository = apostaRepository;
        this.clock = clock;
    }

    /**
     * Valida todas as regras de negócio para o registro de uma aposta simples (UC15).
     * RN05: valor entre R$ 1,00 e R$ 1.000,00 com até 2 casas decimais e odd maior que 1,00;
     * RN03: evento com status ABERTO e horário de início no futuro;
     * RN02: saldo suficiente do apostador para cobrir o valor da aposta;
     * RF08 / UC12: quando houver limite diário configurado, a soma apostada no dia não pode exceder o limite.
     *
     * @param apostador apostador que realiza a aposta
     * @param opcaoAposta opção de aposta selecionada
     * @param valor valor apostado
     * @throws DadoInvalidoException se o valor ou a odd violarem a RN05 ou a precisão exigida
     * @throws EventoNaoAbertoException se o evento não estiver ABERTO ou já tiver iniciado (RN03)
     * @throws SaldoInsuficienteException se o saldo do apostador for insuficiente (RN02)
     * @throws LimiteDiarioExcedidoException se o valor somado ao total apostado no dia exceder o limite diário (RF08)
     */
    public void validar(Apostador apostador, OpcaoAposta opcaoAposta, BigDecimal valor) {
        BigDecimal valorNormalizado = validarValor(valor);
        validarOdd(opcaoAposta);
        validarEventoAbertoENaoIniciado(opcaoAposta);
        validarSaldoELimiteDiario(apostador, valorNormalizado);
    }

    /**
     * Valida todas as regras de negócio para o registro de uma aposta múltipla (UC13 / UC15).
     * RN05: valor entre R$ 1,00 e R$ 1.000,00 com até 2 casas decimais, odds individuais maiores que 1,00
     * e proteção contra overflow numérico da odd combinada e do retorno potencial;
     * RN03: todos os eventos devem estar ABERTO e com horário de início no futuro;
     * RN02: saldo suficiente do apostador para cobrir o valor da aposta;
     * RF08 / UC12: respeito ao limite diário quando configurado.
     *
     * @param apostador apostador que realiza a aposta
     * @param opcoes lista de opções selecionadas
     * @param valor valor apostado
     * @throws DadoInvalidoException se o valor, a lista de opções ou alguma odd forem inválidos (RN05)
     * @throws RegraNegocioException se a odd combinada ou retorno potencial excederem {@code decimal(12,2)}
     * @throws EventoNaoAbertoException se algum evento não estiver ABERTO ou já tiver iniciado (RN03)
     * @throws SaldoInsuficienteException se o saldo do apostador for insuficiente (RN02)
     * @throws LimiteDiarioExcedidoException se o valor somado ao total apostado no dia exceder o limite diário (RF08)
     */
    public void validarMultipla(Apostador apostador, List<OpcaoAposta> opcoes, BigDecimal valor) {
        BigDecimal valorNormalizado = validarValor(valor);

        if (opcoes == null || opcoes.size() < 2) {
            throw new DadoInvalidoException("A aposta múltipla exige pelo menos duas seleções");
        }
        for (OpcaoAposta opcao : opcoes) {
            validarOdd(opcao);
        }

        BigDecimal oddTotal = opcoes.stream()
                .map(o -> o.getOdd().setScale(2, RoundingMode.HALF_UP))
                .reduce(BigDecimal.ONE, BigDecimal::multiply)
                .setScale(2, RoundingMode.HALF_UP);
        BigDecimal retornoPotencial = valorNormalizado.multiply(oddTotal).setScale(2, RoundingMode.HALF_UP);

        if (oddTotal.compareTo(MAX_VALOR_DECIMAL_12_2) > 0
                || retornoPotencial.compareTo(MAX_VALOR_DECIMAL_12_2) > 0) {
            throw new RegraNegocioException(
                    "A odd combinada ou o retorno potencial excede o limite máximo permitido");
        }

        for (OpcaoAposta opcao : opcoes) {
            validarEventoAbertoENaoIniciado(opcao);
        }

        validarSaldoELimiteDiario(apostador, valorNormalizado);
    }

    private BigDecimal validarValor(BigDecimal valor) {
        if (valor == null) {
            throw new DadoInvalidoException("O valor da aposta é obrigatório");
        }
        if (valor.stripTrailingZeros().scale() > 2) {
            throw new DadoInvalidoException("O valor da aposta deve ter no máximo 2 casas decimais");
        }
        if (valor.compareTo(VALOR_MINIMO_APOSTA) < 0 || valor.compareTo(VALOR_MAXIMO_APOSTA) > 0) {
            throw new DadoInvalidoException("O valor da aposta deve estar entre R$ 1,00 e R$ 1.000,00");
        }
        return valor.setScale(2, RoundingMode.HALF_UP);
    }

    private void validarOdd(OpcaoAposta opcaoAposta) {
        if (opcaoAposta == null
                || opcaoAposta.getOdd() == null
                || opcaoAposta.getOdd().compareTo(BigDecimal.ONE) <= 0) {
            throw new DadoInvalidoException("A odd da opção de aposta deve ser maior que 1,00");
        }
    }

    private void validarEventoAbertoENaoIniciado(OpcaoAposta opcaoAposta) {
        Evento evento = opcaoAposta.getEvento();
        if (evento == null || evento.getStatus() != StatusEvento.ABERTO) {
            throw new EventoNaoAbertoException("Não é possível apostar em um evento que não está aberto");
        }
        if (evento.getDataHoraInicio() == null || !evento.getDataHoraInicio().isAfter(LocalDateTime.now(clock))) {
            throw new EventoNaoAbertoException("Não é possível apostar em um evento que já iniciou");
        }
    }

    private void validarSaldoELimiteDiario(Apostador apostador, BigDecimal valorNormalizado) {
        BigDecimal saldoAtual = (apostador != null && apostador.getSaldo() != null)
                ? apostador.getSaldo().setScale(2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

        if (saldoAtual.compareTo(valorNormalizado) < 0) {
            throw new SaldoInsuficienteException("Saldo insuficiente para realizar a aposta");
        }

        if (apostador != null && apostador.getLimiteDiario() != null && apostaRepository != null) {
            LocalDate hoje = LocalDate.now(clock);
            LocalDateTime inicioDia = hoje.atStartOfDay();
            LocalDateTime fimExclusivoDia = hoje.plusDays(1).atStartOfDay();
            BigDecimal totalApostadoHoje = apostaRepository.somarValorApostadoNoPeriodo(
                    apostador.getId(), inicioDia, fimExclusivoDia);
            BigDecimal acumuladoHoje = totalApostadoHoje != null
                    ? totalApostadoHoje.setScale(2, RoundingMode.HALF_UP)
                    : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
            BigDecimal limiteDiario = apostador.getLimiteDiario().setScale(2, RoundingMode.HALF_UP);

            if (acumuladoHoje.add(valorNormalizado).compareTo(limiteDiario) > 0) {
                throw new LimiteDiarioExcedidoException("Limite diário de apostas excedido");
            }
        }
    }
}
