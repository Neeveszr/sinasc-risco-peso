package br.edu.unifsa.sinasc.dto;

import java.time.Instant;

import com.fasterxml.jackson.databind.JsonNode;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import br.edu.unifsa.sinasc.model.FaixaRisco;
import br.edu.unifsa.sinasc.model.Predicao;
import br.edu.unifsa.sinasc.model.StatusRevisao;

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

    public record RevisaoRequest(
            @NotBlank(message = "o motivo da revisão é obrigatório")
            @Size(max = 500, message = "o motivo deve ter no máximo 500 caracteres")
            String motivo
    ) {
    }

    public record RevisaoResponse(
            Long predicaoId,
            StatusRevisao status,
            String motivo
    ) {
    }
}
