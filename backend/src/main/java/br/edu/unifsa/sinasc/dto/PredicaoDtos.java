package br.edu.unifsa.sinasc.dto;

import java.time.Instant;

import com.fasterxml.jackson.databind.JsonNode;

import br.edu.unifsa.sinasc.model.FaixaRisco;
import br.edu.unifsa.sinasc.model.Predicao;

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
            Instant criadoEm,
            boolean revisaoSolicitada
    ) {
        public static PredicaoResponse de(
                Predicao predicao,
                boolean revisaoSolicitada) {

            return new PredicaoResponse(
                    predicao.getId(),
                    predicao.getRegistroAnalise().getId(),
                    predicao.getUsuario().getId(),
                    predicao.getScore(),
                    predicao.getFaixaRisco(),
                    predicao.getFatoresShap(),
                    predicao.getVersaoModelo(),
                    predicao.getCriadoEm(),
                    revisaoSolicitada
            );
        }
    }
}
