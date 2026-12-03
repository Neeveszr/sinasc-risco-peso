package br.edu.unifsa.sinasc.service;

import java.time.Instant;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.edu.unifsa.sinasc.dto.RevisaoDtos.RevisaoDetalhe;
import br.edu.unifsa.sinasc.exception.ConflitoException;
import br.edu.unifsa.sinasc.exception.RecursoNaoEncontradoException;
import br.edu.unifsa.sinasc.security.AuthUser;
import br.edu.unifsa.sinasc.repository.UsuarioRepository;
import br.edu.unifsa.sinasc.entity.RevisaoHumana;
import br.edu.unifsa.sinasc.entity.StatusRevisao;
import br.edu.unifsa.sinasc.repository.RevisaoHumanaRepository;

/** Fila de pedidos de revisão humana e a resposta do gestor/auditor. */
@Service
public class RevisaoService {

    private final RevisaoHumanaRepository revisaoRepository;
    private final UsuarioRepository usuarioRepository;

    public RevisaoService(RevisaoHumanaRepository revisaoRepository, UsuarioRepository usuarioRepository) {
        this.revisaoRepository = revisaoRepository;
        this.usuarioRepository = usuarioRepository;
    }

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

        return RevisaoDetalhe.de(revisaoRepository.save(revisao));
    }
}
