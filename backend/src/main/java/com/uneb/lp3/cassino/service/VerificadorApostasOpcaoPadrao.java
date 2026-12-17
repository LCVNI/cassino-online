package com.uneb.lp3.cassino.service;

import org.springframework.stereotype.Component;

@Component
public class VerificadorApostasOpcaoPadrao implements VerificadorApostasOpcao {

    @Override
    public boolean possuiApostasVinculadas(Long opcaoApostaId) {
        return false;
    }
}
