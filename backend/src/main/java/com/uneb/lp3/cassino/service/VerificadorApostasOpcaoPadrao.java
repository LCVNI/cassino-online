package com.uneb.lp3.cassino.service;

import com.uneb.lp3.cassino.repository.ApostaRepository;
import com.uneb.lp3.cassino.repository.ApostaSelecaoRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

@Component
public class VerificadorApostasOpcaoPadrao implements VerificadorApostasOpcao {

    private final ApostaRepository apostaRepository;
    private final ApostaSelecaoRepository apostaSelecaoRepository;

    @Autowired
    public VerificadorApostasOpcaoPadrao(
            ApostaRepository apostaRepository,
            ApostaSelecaoRepository apostaSelecaoRepository) {
        this.apostaRepository = apostaRepository;
        this.apostaSelecaoRepository = apostaSelecaoRepository;
    }

    public VerificadorApostasOpcaoPadrao(ApostaRepository apostaRepository) {
        this(apostaRepository, null);
    }

    @Override
    public boolean possuiApostasVinculadas(Long opcaoApostaId) {
        return apostaRepository.existsByOpcaoApostaId(opcaoApostaId)
                || (apostaSelecaoRepository != null && apostaSelecaoRepository.existsByOpcaoApostaId(opcaoApostaId));
    }
}
