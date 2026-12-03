package br.edu.unifsa.sinasc.controller;

import java.net.URI;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import br.edu.unifsa.sinasc.dto.RegistroAnaliseDtos.RegistroRequest;
import br.edu.unifsa.sinasc.dto.RegistroAnaliseDtos.RegistroResponse;
import br.edu.unifsa.sinasc.security.AuthUser;
import br.edu.unifsa.sinasc.security.Permissoes;
import br.edu.unifsa.sinasc.service.RegistroAnaliseService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/registros")
@Tag(name = "Registros de análise", description = "Gerenciamento dos registros de análise SINASC")
@SecurityRequirement(name = "bearerAuth")
public class RegistroAnaliseController {

    private final RegistroAnaliseService registroService;

    public RegistroAnaliseController(RegistroAnaliseService registroService) {
        this.registroService = registroService;
    }

    @Operation(summary = "Lista registros de análise")
    @GetMapping
    @PreAuthorize(Permissoes.QUALQUER_PERFIL)
    public Page<RegistroResponse> listar(
            @AuthenticationPrincipal AuthUser logado,
            @PageableDefault(size = 20, sort = "criadoEm", direction = Sort.Direction.DESC) Pageable pageable) {
        return registroService.listar(logado, pageable);
    }

    @Operation(summary = "Busca um registro de análise pelo ID")
    @GetMapping("/{id}")
    @PreAuthorize(Permissoes.QUALQUER_PERFIL)
    public RegistroResponse buscar(@PathVariable Long id, @AuthenticationPrincipal AuthUser logado) {
        return registroService.buscar(id, logado);
    }

    @Operation(summary = "Cria um registro de análise")
    @PostMapping
    @PreAuthorize(Permissoes.OPERADOR)
    public ResponseEntity<RegistroResponse> criar(@Valid @RequestBody RegistroRequest dados,
                                                  @AuthenticationPrincipal AuthUser logado) {
        RegistroResponse criado = registroService.criar(dados, logado);
        URI local = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(criado.id())
                .toUri();
        return ResponseEntity.created(local).body(criado);
    }

    @Operation(summary = "Atualiza um registro de análise")
    @PutMapping("/{id}")
    @PreAuthorize(Permissoes.OPERADOR)
    public RegistroResponse atualizar(@PathVariable Long id,
                                      @Valid @RequestBody RegistroRequest dados,
                                      @AuthenticationPrincipal AuthUser logado) {
        return registroService.atualizar(id, dados, logado);
    }

    @Operation(summary = "Exclui um registro de análise")
    @DeleteMapping("/{id}")
    @PreAuthorize(Permissoes.OPERADOR)
    public ResponseEntity<Void> excluir(@PathVariable Long id, @AuthenticationPrincipal AuthUser logado) {
        registroService.excluir(id, logado);
        return ResponseEntity.noContent().build();
    }
}
