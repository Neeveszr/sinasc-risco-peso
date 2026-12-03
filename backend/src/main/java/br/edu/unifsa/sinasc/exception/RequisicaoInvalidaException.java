package br.edu.unifsa.sinasc.exception;

/** Vira HTTP 400: parâmetros de consulta incoerentes (ex.: data inicial depois da final). */
public class RequisicaoInvalidaException extends RuntimeException {

    public RequisicaoInvalidaException(String mensagem) {
        super(mensagem);
    }
}
