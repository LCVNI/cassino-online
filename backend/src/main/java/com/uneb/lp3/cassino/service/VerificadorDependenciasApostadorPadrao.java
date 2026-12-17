package com.uneb.lp3.cassino.service;

import org.springframework.stereotype.Component;

@Component
public class VerificadorDependenciasApostadorPadrao implements VerificadorDependenciasApostador {

    @Override
    public boolean possuiDependencias(Long apostadorId) {
        return false;
    }
}
