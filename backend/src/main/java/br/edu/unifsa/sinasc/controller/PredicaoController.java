package br.edu.unifsa.sinasc.controller;

import java.time.Instant;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import br.edu.unifsa.sinasc.service.AuditoriaService;
import br.edu.unifsa.sinasc.dto.PredicaoDtos.PredicaoResponse;
import br.edu.unifsa.sinasc.dto.PredicaoDtos.RevisaoRequest;
import br.edu.unifsa.sinasc.dto.PredicaoDtos.RevisaoResponse;
import br.edu.unifsa.sinasc.security.AuthUser;
import br.edu.unifsa.sinasc.security.Permissoes;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import br.edu.unifsa.sinasc.entity.FaixaRisco;
import br.edu.unifsa.sinasc.entity.Predicao;
import br.edu.unifsa.sinasc.service.PredicaoService;

@RestController
@RequestMapping("/api")
@Tag(name = "Predições", description = "Geração e consulta de predições de risco")
@SecurityRequirement(name = "bearerAuth")
public class PredicaoController {

    private final PredicaoService predicaoService;
    private final AuditoriaService auditoriaService;

    public PredicaoController(
            PredicaoService predicaoService,
            AuditoriaService auditoriaService) {
        this.predicaoService = predicaoService;
        this.auditoriaService = auditoriaService;
    }

    @Operation(summary = "Gera uma predição para um registro de análise")
    @PostMapping("/registros/{registroId}/predicoes")
    @PreAuthorize(Permissoes.OPERADOR)
    @ResponseStatus(HttpStatus.CREATED)
    public PredicaoResponse gerar(
            @PathVariable Long registroId,
            @AuthenticationPrincipal AuthUser logado) {

        PredicaoResponse resposta =
                predicaoService.gerar(registroId, logado);

        auditoriaService.registrar(
                logado.id(),
                "PREDICAO_CRIAR",
                "predicao/" + resposta.id());

        return resposta;
    }

    @Operation(summary = "Solicita revisão humana de uma predição")
    @PostMapping("/predicoes/{id}/revisao")
    @PreAuthorize(Permissoes.OPERADOR)
    @ResponseStatus(HttpStatus.CREATED)
    public RevisaoResponse solicitarRevisao(
            @PathVariable Long id,
            @Valid @RequestBody RevisaoRequest request,
            @AuthenticationPrincipal AuthUser logado) {

        RevisaoResponse resposta =
                predicaoService.solicitarRevisao(id, request.motivo(), logado);

        auditoriaService.registrar(
                logado.id(),
                "REVISAO_SOLICITAR",
                "predicao/" + id);

        return resposta;
    }

    @Operation(summary = "Lista predições com filtros")
    @GetMapping("/predicoes")
    @PreAuthorize(Permissoes.GESTOR_AUDITOR)
    public Page<PredicaoResponse> listar(
            @RequestParam(required = false) Long usuarioId,
            @RequestParam(required = false) FaixaRisco faixaRisco,
            @RequestParam(required = false) Instant inicio,
            @RequestParam(required = false) Instant fim,
            @PageableDefault(
                    size = 20,
                    sort = "criadoEm",
                    direction = Sort.Direction.DESC
            ) Pageable pageable) {

        return predicaoService.listar(
                usuarioId,
                faixaRisco,
                inicio,
                fim,
                pageable);
    }
}
