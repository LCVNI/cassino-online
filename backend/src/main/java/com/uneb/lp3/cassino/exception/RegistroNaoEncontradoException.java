package com.uneb.lp3.cassino.exception;

public class RegistroNaoEncontradoException extends RuntimeException {

    public RegistroNaoEncontradoException(Long id) {
        super("Registro não encontrado com o id: " + id);
    }

    public RegistroNaoEncontradoException(String mensagem) {
        super(mensagem);
    }
}
