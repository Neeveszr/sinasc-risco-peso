package br.edu.unifsa.sinasc.exception;

/** Vira HTTP 422: os campos são válidos, mas juntos quebram uma regra (ex.: partos maiores que gestações). */
public class RegraNegocioException extends RuntimeException {

    public RegraNegocioException(String mensagem) {
        super(mensagem);
    }
}
