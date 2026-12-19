package com.uneb.lp3.cassino.service;

import com.uneb.lp3.cassino.repository.ApostaRepository;
import com.uneb.lp3.cassino.repository.TransacaoRepository;
import org.springframework.stereotype.Component;

@Component
public class VerificadorDependenciasApostadorPadrao implements VerificadorDependenciasApostador {

    private final TransacaoRepository transacaoRepository;
    private final ApostaRepository apostaRepository;

    public VerificadorDependenciasApostadorPadrao(
            TransacaoRepository transacaoRepository,
            ApostaRepository apostaRepository) {
        this.transacaoRepository = transacaoRepository;
        this.apostaRepository = apostaRepository;
    }

    @Override
    public boolean possuiDependencias(Long apostadorId) {
        return transacaoRepository.existsByApostadorId(apostadorId)
                || apostaRepository.existsByApostadorId(apostadorId);
    }
}
