package com.uneb.lp3.cassino.service;

import com.uneb.lp3.cassino.dto.CancelamentoResumoResponseDTO;
import com.uneb.lp3.cassino.dto.LiquidacaoResumoResponseDTO;
import com.uneb.lp3.cassino.enums.StatusAposta;
import com.uneb.lp3.cassino.enums.StatusEvento;
import com.uneb.lp3.cassino.enums.TipoTransacao;
import com.uneb.lp3.cassino.exception.DadoInvalidoException;
import com.uneb.lp3.cassino.exception.EventoNaoAbertoException;
import com.uneb.lp3.cassino.exception.RegistroNaoEncontradoException;
import com.uneb.lp3.cassino.exception.RegraNegocioException;
import com.uneb.lp3.cassino.model.Aposta;
import com.uneb.lp3.cassino.model.ApostaSelecao;
import com.uneb.lp3.cassino.model.Evento;
import com.uneb.lp3.cassino.model.OpcaoAposta;
import com.uneb.lp3.cassino.repository.ApostaRepository;
import com.uneb.lp3.cassino.repository.ApostaSelecaoRepository;
import com.uneb.lp3.cassino.repository.EventoRepository;
import com.uneb.lp3.cassino.repository.OpcaoApostaRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class LiquidacaoService {

    private final EventoRepository eventoRepository;
    private final OpcaoApostaRepository opcaoApostaRepository;
    private final ApostaRepository apostaRepository;
    private final ApostaSelecaoRepository apostaSelecaoRepository;
    private final CarteiraService carteiraService;

    @Autowired
    public LiquidacaoService(
            EventoRepository eventoRepository,
            OpcaoApostaRepository opcaoApostaRepository,
            ApostaRepository apostaRepository,
            ApostaSelecaoRepository apostaSelecaoRepository,
            CarteiraService carteiraService) {
        this.eventoRepository = eventoRepository;
        this.opcaoApostaRepository = opcaoApostaRepository;
        this.apostaRepository = apostaRepository;
        this.apostaSelecaoRepository = apostaSelecaoRepository;
        this.carteiraService = carteiraService;
    }

    public LiquidacaoService(
            EventoRepository eventoRepository,
            OpcaoApostaRepository opcaoApostaRepository,
            ApostaRepository apostaRepository,
            CarteiraService carteiraService) {
        this(eventoRepository, opcaoApostaRepository, apostaRepository, null, carteiraService);
    }

    /**
     * Encerra um evento esportivo e liquida atomicamente todas as apostas simples e seleções múltiplas pendentes (UC07 / UC13).
     * RN04: impede dupla liquidação e alteração de evento não aberto;
     * D5: prêmio calculado como {@code valor * oddRegistrada} com 2 casas decimais e {@link RoundingMode#HALF_UP};
     * UC13: apostas múltiplas seguem a hierarquia {@code Evento -> Aposta (id asc) -> Apostador (@Version)} e só pagam
     * quando todas as seleções não anuladas tiverem sido vencidas;
     * UC16: credita prêmios na carteira via transação {@code PREMIO}.
     *
     * @param eventoId identificador do evento a encerrar
     * @param opcaoVencedoraId identificador da opção vencedora pertencente ao evento
     * @return resumo da liquidação com contagens de apostas ganhas/perdidas e total pago
     * @throws DadoInvalidoException se {@code eventoId} ou {@code opcaoVencedoraId} forem nulos
     * @throws RegistroNaoEncontradoException se o evento ou a opção vencedora não existirem
     * @throws EventoNaoAbertoException se o evento já estiver encerrado ou cancelado
     * @throws RegraNegocioException se a opção vencedora não pertencer ao evento informado
     */
    @Transactional
    public LiquidacaoResumoResponseDTO encerrar(Long eventoId, Long opcaoVencedoraId) {
        if (eventoId == null) {
            throw new DadoInvalidoException("O identificador do evento é obrigatório");
        }
        if (opcaoVencedoraId == null) {
            throw new DadoInvalidoException("A opção vencedora é obrigatória");
        }

        Evento evento = eventoRepository.buscarPorIdComBloqueio(eventoId)
                .orElseThrow(() -> new RegistroNaoEncontradoException(eventoId));

        if (evento.getStatus() == StatusEvento.ENCERRADO) {
            throw new EventoNaoAbertoException("Evento já liquidado");
        }
        if (evento.getStatus() == StatusEvento.CANCELADO) {
            throw new EventoNaoAbertoException("Não é possível encerrar um evento cancelado");
        }
        if (evento.getStatus() != StatusEvento.ABERTO) {
            throw new EventoNaoAbertoException("Apenas eventos com status ABERTO podem ser encerrados");
        }

        OpcaoAposta opcaoVencedora = opcaoApostaRepository.findById(opcaoVencedoraId)
                .orElseThrow(() -> new RegistroNaoEncontradoException(opcaoVencedoraId));

        Long eventoDaOpcaoId = opcaoVencedora.getEvento() != null ? opcaoVencedora.getEvento().getId() : null;
        if (!evento.getId().equals(eventoDaOpcaoId)) {
            throw new RegraNegocioException("A opção vencedora informada não pertence a este evento");
        }

        List<Aposta> pendentes = apostaRepository.buscarPorEventoEStatus(eventoId, StatusAposta.PENDENTE);

        long ganhas = 0;
        long perdidas = 0;
        BigDecimal totalPago = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

        for (Aposta aposta : pendentes) {
            if (aposta.getStatus() != StatusAposta.PENDENTE) {
                continue;
            }

            Long opcaoDaApostaId = aposta.getOpcaoAposta() != null ? aposta.getOpcaoAposta().getId() : null;
            if (opcaoVencedoraId.equals(opcaoDaApostaId)) {
                BigDecimal premio = aposta.getValor()
                        .multiply(aposta.getOddRegistrada())
                        .setScale(2, RoundingMode.HALF_UP);
                aposta.setStatus(StatusAposta.GANHA);
                aposta.setPremio(premio);
                apostaRepository.save(aposta);

                carteiraService.registrarTransacao(
                        aposta.getApostador(),
                        TipoTransacao.PREMIO,
                        premio,
                        aposta.getId()
                );

                ganhas++;
                totalPago = totalPago.add(premio);
            } else {
                aposta.setStatus(StatusAposta.PERDIDA);
                aposta.setPremio(null);
                apostaRepository.save(aposta);

                perdidas++;
            }
        }

        if (apostaSelecaoRepository != null) {
            List<ApostaSelecao> selecoesDoEvento =
                    apostaSelecaoRepository.buscarPorEventoEStatus(eventoId, StatusAposta.PENDENTE);
            if (!selecoesDoEvento.isEmpty()) {
                List<Long> apostaIdsOrdenados = selecoesDoEvento.stream()
                        .map(s -> s.getAposta().getId())
                        .distinct()
                        .sorted()
                        .toList();

                List<Aposta> apostasBloqueadas = apostaRepository.buscarPorIdsComBloqueio(apostaIdsOrdenados);
                for (Aposta aposta : apostasBloqueadas) {
                    List<ApostaSelecao> selecoes = aposta.getSelecoes();
                    ApostaSelecao selecaoDoEvento = buscarSelecaoPendenteDoEvento(selecoes, eventoId);
                    if (selecaoDoEvento == null) {
                        continue;
                    }

                    Long opcaoSelecaoId = selecaoDoEvento.getOpcaoAposta() != null
                            ? selecaoDoEvento.getOpcaoAposta().getId()
                            : null;
                    boolean ganhouSelecao = opcaoVencedoraId.equals(opcaoSelecaoId);
                    selecaoDoEvento.setStatus(ganhouSelecao ? StatusAposta.GANHA : StatusAposta.PERDIDA);

                    if (aposta.getStatus() != StatusAposta.PENDENTE) {
                        apostaRepository.save(aposta);
                        continue;
                    }

                    if (!ganhouSelecao) {
                        aposta.setStatus(StatusAposta.PERDIDA);
                        aposta.setPremio(null);
                        apostaRepository.save(aposta);
                        perdidas++;
                    } else {
                        List<ApostaSelecao> ativas = selecoes.stream()
                                .filter(s -> s.getStatus() != StatusAposta.ANULADA)
                                .toList();
                        boolean temPendente = ativas.stream()
                                .anyMatch(s -> s.getStatus() == StatusAposta.PENDENTE);
                        boolean temPerdida = ativas.stream()
                                .anyMatch(s -> s.getStatus() == StatusAposta.PERDIDA);

                        if (!temPendente && !temPerdida) {
                            BigDecimal premio = aposta.getValor()
                                    .multiply(aposta.getOddRegistrada())
                                    .setScale(2, RoundingMode.HALF_UP);
                            aposta.setStatus(StatusAposta.GANHA);
                            aposta.setPremio(premio);
                            apostaRepository.save(aposta);

                            carteiraService.registrarTransacao(
                                    aposta.getApostador(),
                                    TipoTransacao.PREMIO,
                                    premio,
                                    aposta.getId()
                            );

                            ganhas++;
                            totalPago = totalPago.add(premio);
                        } else {
                            apostaRepository.save(aposta);
                        }
                    }
                }
            }
        }

        evento.setStatus(StatusEvento.ENCERRADO);
        eventoRepository.save(evento);

        return new LiquidacaoResumoResponseDTO(
                evento.getId(),
                StatusEvento.ENCERRADO,
                opcaoVencedoraId,
                ganhas,
                perdidas,
                totalPago.setScale(2, RoundingMode.HALF_UP)
        );
    }

    /**
     * Cancela um evento esportivo aberto, estorna apostas simples pendentes e trata seleções múltiplas (UC08 / UC13).
     * RN04: impede cancelamento de eventos já encerrados ou já cancelados;
     * UC13: anula apenas a seleção do evento cancelado e recalcula a odd total com as seleções ativas restantes
     * (liquidando imediatamente se todas as restantes já estiverem ganhas, ou estornando a aposta caso todas sejam anuladas);
     * UC16: estorna integralmente o valor apostado via transação {@code ESTORNO} quando aplicável.
     *
     * @param eventoId identificador do evento a cancelar
     * @return resumo do cancelamento com quantidade de apostas anuladas e total estornado
     * @throws DadoInvalidoException se {@code eventoId} for nulo
     * @throws RegistroNaoEncontradoException se o evento não existir
     * @throws EventoNaoAbertoException se o evento não estiver com status {@code ABERTO}
     */
    @Transactional
    public CancelamentoResumoResponseDTO cancelar(Long eventoId) {
        if (eventoId == null) {
            throw new DadoInvalidoException("O identificador do evento é obrigatório");
        }

        Evento evento = eventoRepository.buscarPorIdComBloqueio(eventoId)
                .orElseThrow(() -> new RegistroNaoEncontradoException(eventoId));

        if (evento.getStatus() != StatusEvento.ABERTO) {
            throw new EventoNaoAbertoException("Apenas eventos com status ABERTO podem ser cancelados");
        }

        List<Aposta> pendentes = apostaRepository.buscarPorEventoEStatus(eventoId, StatusAposta.PENDENTE);

        long anuladas = 0;
        BigDecimal totalEstornado = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

        for (Aposta aposta : pendentes) {
            if (aposta.getStatus() != StatusAposta.PENDENTE) {
                continue;
            }

            BigDecimal estorno = aposta.getValor().setScale(2, RoundingMode.HALF_UP);
            aposta.setStatus(StatusAposta.ANULADA);
            aposta.setPremio(null);
            apostaRepository.save(aposta);

            carteiraService.registrarTransacao(
                    aposta.getApostador(),
                    TipoTransacao.ESTORNO,
                    estorno,
                    aposta.getId()
            );

            anuladas++;
            totalEstornado = totalEstornado.add(estorno);
        }

        if (apostaSelecaoRepository != null) {
            List<ApostaSelecao> selecoesDoEvento =
                    apostaSelecaoRepository.buscarPorEventoEStatus(eventoId, StatusAposta.PENDENTE);
            if (!selecoesDoEvento.isEmpty()) {
                List<Long> apostaIdsOrdenados = selecoesDoEvento.stream()
                        .map(s -> s.getAposta().getId())
                        .distinct()
                        .sorted()
                        .toList();

                List<Aposta> apostasBloqueadas = apostaRepository.buscarPorIdsComBloqueio(apostaIdsOrdenados);
                for (Aposta aposta : apostasBloqueadas) {
                    List<ApostaSelecao> selecoes = aposta.getSelecoes();
                    ApostaSelecao selecaoDoEvento = buscarSelecaoPendenteDoEvento(selecoes, eventoId);
                    if (selecaoDoEvento == null) {
                        continue;
                    }

                    selecaoDoEvento.setStatus(StatusAposta.ANULADA);

                    if (aposta.getStatus() != StatusAposta.PENDENTE) {
                        apostaRepository.save(aposta);
                        continue;
                    }

                    List<ApostaSelecao> ativas = selecoes.stream()
                            .filter(s -> s.getStatus() != StatusAposta.ANULADA)
                            .toList();

                    if (ativas.isEmpty()) {
                        BigDecimal estorno = aposta.getValor().setScale(2, RoundingMode.HALF_UP);
                        aposta.setStatus(StatusAposta.ANULADA);
                        aposta.setPremio(null);
                        apostaRepository.save(aposta);

                        carteiraService.registrarTransacao(
                                aposta.getApostador(),
                                TipoTransacao.ESTORNO,
                                estorno,
                                aposta.getId()
                        );

                        anuladas++;
                        totalEstornado = totalEstornado.add(estorno);
                    } else {
                        BigDecimal novaOdd = ativas.stream()
                                .map(ApostaSelecao::getOddRegistrada)
                                .reduce(BigDecimal.ONE, BigDecimal::multiply)
                                .setScale(2, RoundingMode.HALF_UP);
                        aposta.setOddRegistrada(novaOdd);

                        if (ativas.stream().allMatch(s -> s.getStatus() == StatusAposta.GANHA)) {
                            BigDecimal premio = aposta.getValor()
                                    .multiply(novaOdd)
                                    .setScale(2, RoundingMode.HALF_UP);
                            aposta.setStatus(StatusAposta.GANHA);
                            aposta.setPremio(premio);
                            apostaRepository.save(aposta);

                            carteiraService.registrarTransacao(
                                    aposta.getApostador(),
                                    TipoTransacao.PREMIO,
                                    premio,
                                    aposta.getId()
                            );
                        } else {
                            apostaRepository.save(aposta);
                        }
                    }
                }
            }
        }

        evento.setStatus(StatusEvento.CANCELADO);
        eventoRepository.save(evento);

        return new CancelamentoResumoResponseDTO(
                evento.getId(),
                StatusEvento.CANCELADO,
                anuladas,
                totalEstornado.setScale(2, RoundingMode.HALF_UP)
        );
    }

    private ApostaSelecao buscarSelecaoPendenteDoEvento(List<ApostaSelecao> selecoes, Long eventoId) {
        if (selecoes == null) {
            return null;
        }
        return selecoes.stream()
                .filter(s -> s.getStatus() == StatusAposta.PENDENTE
                        && s.getOpcaoAposta() != null
                        && s.getOpcaoAposta().getEvento() != null
                        && eventoId.equals(s.getOpcaoAposta().getEvento().getId()))
                .findFirst()
                .orElse(null);
    }
}
