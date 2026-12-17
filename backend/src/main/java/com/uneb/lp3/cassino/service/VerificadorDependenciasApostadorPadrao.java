package com.uneb.lp3.cassino.service;

import com.uneb.lp3.cassino.repository.TransacaoRepository;
import org.springframework.stereotype.Component;

@Component
public class VerificadorDependenciasApostadorPadrao implements VerificadorDependenciasApostador {

    private final TransacaoRepository transacaoRepository;

    public VerificadorDependenciasApostadorPadrao(TransacaoRepository transacaoRepository) {
        this.transacaoRepository = transacaoRepository;
    }

    @Override
    public boolean possuiDependencias(Long apostadorId) {
        return transacaoRepository.existsByApostadorId(apostadorId);
    }
}
