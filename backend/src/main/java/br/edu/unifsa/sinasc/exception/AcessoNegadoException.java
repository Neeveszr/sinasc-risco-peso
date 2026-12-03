package br.edu.unifsa.sinasc.exception;

/** Vira HTTP 403 (ex.: operador tentando agir sobre a predição de outro operador). */
public class AcessoNegadoException extends RuntimeException {

    public AcessoNegadoException(String mensagem) {
        super(mensagem);
    }
}
