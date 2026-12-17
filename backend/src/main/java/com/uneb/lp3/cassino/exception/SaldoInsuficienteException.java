package com.uneb.lp3.cassino.exception;

public class SaldoInsuficienteException extends RegraNegocioException {

    public SaldoInsuficienteException(String mensagem) {
        super(mensagem);
    }
}
