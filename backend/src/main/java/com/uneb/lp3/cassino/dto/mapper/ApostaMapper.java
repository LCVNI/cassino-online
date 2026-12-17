package com.uneb.lp3.cassino.dto.mapper;

import com.uneb.lp3.cassino.dto.ApostaResponseDTO;
import com.uneb.lp3.cassino.dto.ApostaSelecaoResponseDTO;
import com.uneb.lp3.cassino.model.Aposta;
import com.uneb.lp3.cassino.model.ApostaSelecao;
import com.uneb.lp3.cassino.model.Evento;
import com.uneb.lp3.cassino.model.OpcaoAposta;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class ApostaMapper {

    public ApostaResponseDTO toDTO(Aposta aposta) {
        return toDTO(aposta, aposta.getSelecoes());
    }

    public ApostaResponseDTO toDTO(Aposta aposta, List<ApostaSelecao> selecoes) {
        Long apostadorId = aposta.getApostador() != null ? aposta.getApostador().getId() : null;
        List<ApostaSelecao> selecoesEfetivas = selecoes != null ? selecoes : List.of();
        boolean multipla = !selecoesEfetivas.isEmpty();

        OpcaoAposta opcao = multipla ? null : aposta.getOpcaoAposta();
        Long opcaoId = opcao != null ? opcao.getId() : null;
        String opcaoDescricao = opcao != null ? opcao.getDescricao() : null;
        Evento evento = opcao != null ? opcao.getEvento() : null;
        Long eventoId = evento != null ? evento.getId() : null;
        String eventoParticipantes = evento != null ? evento.getParticipantes() : null;

        BigDecimal retornoPotencial = (aposta.getValor() != null && aposta.getOddRegistrada() != null)
                ? aposta.getValor().multiply(aposta.getOddRegistrada()).setScale(2, RoundingMode.HALF_UP)
                : null;

        List<ApostaSelecaoResponseDTO> selecoesDTO = selecoesEfetivas.stream()
                .map(this::toSelecaoDTO)
                .toList();

        return new ApostaResponseDTO(
                aposta.getId(),
                apostadorId,
                eventoId,
                opcaoId,
                eventoParticipantes,
                opcaoDescricao,
                aposta.getValor(),
                aposta.getOddRegistrada(),
                retornoPotencial,
                aposta.getPremio(),
                aposta.getStatus(),
                aposta.getDataHora(),
                multipla,
                selecoesDTO
        );
    }

    private ApostaSelecaoResponseDTO toSelecaoDTO(ApostaSelecao selecao) {
        OpcaoAposta opcao = selecao.getOpcaoAposta();
        Long opcaoId = opcao != null ? opcao.getId() : null;
        String opcaoDescricao = opcao != null ? opcao.getDescricao() : null;
        Evento evento = opcao != null ? opcao.getEvento() : null;
        Long eventoId = evento != null ? evento.getId() : null;
        String eventoParticipantes = evento != null ? evento.getParticipantes() : null;

        return new ApostaSelecaoResponseDTO(
                selecao.getId(),
                eventoId,
                opcaoId,
                eventoParticipantes,
                opcaoDescricao,
                selecao.getOddRegistrada(),
                selecao.getStatus()
        );
    }
}
