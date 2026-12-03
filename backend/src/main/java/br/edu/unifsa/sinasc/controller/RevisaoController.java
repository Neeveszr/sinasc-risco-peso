package br.edu.unifsa.sinasc.controller;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import br.edu.unifsa.sinasc.dto.RevisaoDtos.ConclusaoRequest;
import br.edu.unifsa.sinasc.dto.RevisaoDtos.RevisaoDetalhe;
import br.edu.unifsa.sinasc.service.AuditoriaService;
import br.edu.unifsa.sinasc.security.AuthUser;
import br.edu.unifsa.sinasc.security.Permissoes;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import br.edu.unifsa.sinasc.entity.StatusRevisao;
import br.edu.unifsa.sinasc.service.RevisaoService;

@RestController
@RequestMapping("/api/revisoes")
@Tag(name = "Revisões", description = "Pedidos de revisão humana (LGPD, art. 20)")
@SecurityRequirement(name = "bearerAuth")
public class RevisaoController {

    private final RevisaoService revisaoService;
    private final AuditoriaService auditoriaService;

    public RevisaoController(RevisaoService revisaoService, AuditoriaService auditoriaService) {
        this.revisaoService = revisaoService;
        this.auditoriaService = auditoriaService;
    }

    @Operation(summary = "Lista os pedidos de revisão, opcionalmente por situação")
    @GetMapping
    @PreAuthorize(Permissoes.GESTOR_AUDITOR)
    public Page<RevisaoDetalhe> listar(
            @RequestParam(required = false) StatusRevisao status,
            @PageableDefault(size = 20, sort = "solicitadoEm", direction = Sort.Direction.ASC) Pageable pageable) {
        return revisaoService.listar(status, pageable);
    }

    @Operation(summary = "Responde um pedido de revisão com o parecer do gestor/auditor")
    @PutMapping("/{id}/conclusao")
    @PreAuthorize(Permissoes.GESTOR_AUDITOR)
    public RevisaoDetalhe concluir(@PathVariable Long id,
                                   @Valid @RequestBody ConclusaoRequest dados,
                                   @AuthenticationPrincipal AuthUser logado) {
        RevisaoDetalhe resposta = revisaoService.concluir(id, dados.parecer(), logado);
        auditoriaService.registrar(logado.id(), "REVISAO_CONCLUIR", "revisao/" + id);
        return resposta;
    }
}
