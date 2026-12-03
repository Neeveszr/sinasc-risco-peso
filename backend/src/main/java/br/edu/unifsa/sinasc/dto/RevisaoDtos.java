package br.edu.unifsa.sinasc.dto;

import java.time.Instant;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import br.edu.unifsa.sinasc.model.FaixaRisco;
import br.edu.unifsa.sinasc.model.Predicao;
import br.edu.unifsa.sinasc.model.RevisaoHumana;
import br.edu.unifsa.sinasc.model.StatusRevisao;

public final class RevisaoDtos {

    private RevisaoDtos() {
    }

    /** Pedido de revisão humana como o gestor/auditor vê na fila. */
    public record RevisaoDetalhe(
            Long id,
            Long predicaoId,
            Long solicitanteId,
            String motivo,
            StatusRevisao status,
            Instant solicitadoEm,
            Long revisorId,
            String parecer,
            Instant concluidaEm,
            Double score,
            FaixaRisco faixaRisco
    ) {
        public static RevisaoDetalhe de(RevisaoHumana revisao) {
            Predicao predicao = revisao.getPredicao();
            return new RevisaoDetalhe(
                    revisao.getId(),
                    predicao.getId(),
                    revisao.getSolicitante().getId(),
                    revisao.getMotivo(),
                    revisao.getStatus(),
                    revisao.getSolicitadoEm(),
                    revisao.getRevisor() == null ? null : revisao.getRevisor().getId(),
                    revisao.getParecer(),
                    revisao.getConcluidaEm(),
                    predicao.getScore(),
                    predicao.getFaixaRisco());
        }
    }

    /** Pedido de revisão aberto pelo operador sobre uma predição dele. */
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

    /** Resposta do gestor/auditor ao pedido (LGPD, art. 20). */
    public record ConclusaoRequest(
            @NotBlank(message = "o parecer é obrigatório")
            @Size(max = 2000, message = "o parecer deve ter no máximo 2000 caracteres")
            String parecer
    ) {
    }
}
