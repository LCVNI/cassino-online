package com.uneb.lp3.cassino.exception;

import java.util.List;

public record ErroResposta(int status, String mensagem, List<CampoErro> campos) {

    public ErroResposta(int status, String mensagem) {
        this(status, mensagem, List.of());
    }
}
