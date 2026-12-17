package com.uneb.lp3.cassino.dto.mapper;

import com.uneb.lp3.cassino.dto.TransacaoResponseDTO;
import com.uneb.lp3.cassino.model.Transacao;
import org.springframework.stereotype.Component;

@Component
public class TransacaoMapper {

    public TransacaoResponseDTO toDTO(Transacao transacao) {
        Long apostadorId = transacao.getApostador() != null ? transacao.getApostador().getId() : null;
        return new TransacaoResponseDTO(
                transacao.getId(),
                apostadorId,
                transacao.getApostaId(),
                transacao.getTipo(),
                transacao.getValor(),
                transacao.getSaldoApos(),
                transacao.getDataHora()
        );
    }
}
