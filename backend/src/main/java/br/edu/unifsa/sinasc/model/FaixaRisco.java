package br.edu.unifsa.sinasc.model;

import java.util.Locale;

/** Faixa de risco devolvida pelo serviço de IA (percentis 50 e 85 do treino). */
public enum FaixaRisco {
    BAIXO,
    MEDIO,
    ALTO;

    /** Texto do contrato (BAIXO, MEDIO ou ALTO, sem acento). @throws IllegalArgumentException se não for uma faixa conhecida */
    public static FaixaRisco de(String valor) {
        if (valor == null) {
            throw new IllegalArgumentException("faixa de risco ausente");
        }
        return valueOf(valor.trim().toUpperCase(Locale.ROOT));
    }
}
