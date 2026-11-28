package br.edu.unifsa.sinasc.analise;

import java.time.Instant;

import com.fasterxml.jackson.databind.JsonNode;

public final class PredicaoDtos {

    private PredicaoDtos() {
    }

    public record PredicaoResponse(
            Long id,
            Long registroAnaliseId,
            Long usuarioId,
            Double score,
            FaixaRisco faixaRisco,
            JsonNode fatores,
            String versaoModelo,
            Instant criadoEm
    ) {
        public static PredicaoResponse de(Predicao predicao) {
            return new PredicaoResponse(
                    predicao.getId(),
                    predicao.getRegistroAnalise().getId(),
                    predicao.getUsuario().getId(),
                    predicao.getScore(),
                    predicao.getFaixaRisco(),
                    predicao.getFatoresShap(),
                    predicao.getVersaoModelo(),
                    predicao.getCriadoEm()
            );
        }
    }
}
