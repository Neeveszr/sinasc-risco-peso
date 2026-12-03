package br.edu.unifsa.sinasc.service;

import java.time.Instant;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.edu.unifsa.sinasc.dto.RevisaoDtos.RevisaoDetalhe;
import br.edu.unifsa.sinasc.dto.RevisaoDtos.RevisaoResponse;
import br.edu.unifsa.sinasc.exception.AcessoNegadoException;
import br.edu.unifsa.sinasc.exception.ConflitoException;
import br.edu.unifsa.sinasc.exception.RecursoNaoEncontradoException;
import br.edu.unifsa.sinasc.model.Predicao;
import br.edu.unifsa.sinasc.model.RevisaoHumana;
import br.edu.unifsa.sinasc.model.StatusRevisao;
import br.edu.unifsa.sinasc.repository.PredicaoRepository;
import br.edu.unifsa.sinasc.repository.RevisaoHumanaRepository;
import br.edu.unifsa.sinasc.repository.UsuarioRepository;
import br.edu.unifsa.sinasc.security.AuthUser;

/** Revisão humana (LGPD, art. 20): o operador pede, o gestor/auditor responde. */
@Service
public class RevisaoService {

    private final RevisaoHumanaRepository revisaoRepository;
    private final PredicaoRepository predicaoRepository;
    private final UsuarioRepository usuarioRepository;
    private final AuditoriaService auditoriaService;

    public RevisaoService(RevisaoHumanaRepository revisaoRepository,
                          PredicaoRepository predicaoRepository,
                          UsuarioRepository usuarioRepository,
                          AuditoriaService auditoriaService) {
        this.revisaoRepository = revisaoRepository;
        this.predicaoRepository = predicaoRepository;
        this.usuarioRepository = usuarioRepository;
        this.auditoriaService = auditoriaService;
    }

    /** Só quem fez a predição pode pedir a revisão, e só um pedido pendente por vez. */
    @Transactional
    public RevisaoResponse solicitar(Long predicaoId, String motivo, AuthUser logado) {
        Predicao predicao = predicaoRepository.findById(predicaoId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Predição não encontrada."));
        if (!predicao.getUsuario().getId().equals(logado.id())) {
            throw new AcessoNegadoException("Você não tem permissão para solicitar revisão desta predição.");
        }
        if (revisaoRepository.existsByPredicaoIdAndStatus(predicaoId, StatusRevisao.PENDENTE)) {
            throw new ConflitoException("Já existe uma revisão pendente para esta predição.");
        }

        RevisaoHumana revisao = new RevisaoHumana();
        revisao.setPredicao(predicao);
        revisao.setSolicitante(usuarioRepository.getReferenceById(logado.id()));
        revisao.setMotivo(motivo.trim());
        revisaoRepository.save(revisao);

        auditoriaService.registrar(logado.id(), "REVISAO_SOLICITAR", "predicao/" + predicaoId);
        return new RevisaoResponse(predicaoId, revisao.getStatus(), revisao.getMotivo());
    }

    /** Fila do gestor/auditor, opcionalmente por situação. */
    @Transactional(readOnly = true)
    public Page<RevisaoDetalhe> listar(StatusRevisao status, Pageable pageable) {
        Page<RevisaoHumana> pagina = status == null
                ? revisaoRepository.findAll(pageable)
                : revisaoRepository.findByStatus(status, pageable);
        return pagina.map(RevisaoDetalhe::de);
    }

    @Transactional
    public RevisaoDetalhe concluir(Long id, String parecer, AuthUser logado) {
        RevisaoHumana revisao = revisaoRepository.findById(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Pedido de revisão não encontrado."));
        if (revisao.getStatus() == StatusRevisao.CONCLUIDA) {
            throw new ConflitoException("Este pedido de revisão já foi respondido.");
        }
        revisao.setStatus(StatusRevisao.CONCLUIDA);
        revisao.setRevisor(usuarioRepository.getReferenceById(logado.id()));
        revisao.setParecer(parecer.trim());
        revisao.setConcluidaEm(Instant.now());
        RevisaoHumana salva = revisaoRepository.save(revisao);

        auditoriaService.registrar(logado.id(), "REVISAO_CONCLUIR", "revisao/" + id);
        return RevisaoDetalhe.de(salva);
    }
}
