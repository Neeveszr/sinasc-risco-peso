package br.edu.unifsa.sinasc.service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import br.edu.unifsa.sinasc.dto.PredicaoDtos.PredicaoResponse;
import br.edu.unifsa.sinasc.dto.PredicaoDtos.RevisaoResponse;
import br.edu.unifsa.sinasc.exception.ConflitoException;
import br.edu.unifsa.sinasc.exception.RecursoNaoEncontradoException;
import br.edu.unifsa.sinasc.modelo.DadosPredicao;
import br.edu.unifsa.sinasc.modelo.ModeloClient;
import br.edu.unifsa.sinasc.modelo.ResultadoModelo;
import br.edu.unifsa.sinasc.security.AuthUser;
import br.edu.unifsa.sinasc.repository.UsuarioRepository;
import jakarta.persistence.criteria.Predicate;
import br.edu.unifsa.sinasc.entity.FaixaRisco;
import br.edu.unifsa.sinasc.entity.Predicao;
import br.edu.unifsa.sinasc.entity.RegistroAnalise;
import br.edu.unifsa.sinasc.entity.RevisaoHumana;
import br.edu.unifsa.sinasc.entity.StatusRevisao;
import br.edu.unifsa.sinasc.entity.Usuario;
import br.edu.unifsa.sinasc.repository.PredicaoRepository;
import br.edu.unifsa.sinasc.repository.RevisaoHumanaRepository;

@Service
public class PredicaoService {

    private final RegistroAnaliseService registroService;
    private final PredicaoRepository predicaoRepository;
    private final RevisaoHumanaRepository revisaoRepository;
    private final UsuarioRepository usuarioRepository;
    private final ModeloClient modeloClient;
    private final ObjectMapper objectMapper;

    public PredicaoService(
            RegistroAnaliseService registroService,
            PredicaoRepository predicaoRepository,
            RevisaoHumanaRepository revisaoRepository,
            UsuarioRepository usuarioRepository,
            ModeloClient modeloClient,
            ObjectMapper objectMapper) {

        this.registroService = registroService;
        this.predicaoRepository = predicaoRepository;
        this.revisaoRepository = revisaoRepository;
        this.usuarioRepository = usuarioRepository;
        this.modeloClient = modeloClient;
        this.objectMapper = objectMapper;
    }

    public PredicaoResponse gerar(Long registroId, AuthUser logado) {

        // A busca também verifica se o usuário pode acessar o registro.
        RegistroAnalise registro = registroService.buscar(registroId, logado);

        DadosPredicao dados = DadosPredicao.de(registro);
        ResultadoModelo resultado = modeloClient.prever(dados);

        JsonNode fatores = objectMapper.valueToTree(resultado.fatores());

        Predicao predicao = new Predicao();
        predicao.setRegistroAnalise(registro);
        predicao.setUsuario(usuarioRepository.getReferenceById(logado.id()));
        predicao.setScore(resultado.score());
        predicao.setFaixaRisco(resultado.faixaRisco());
        predicao.setFatoresShap(fatores);
        predicao.setVersaoModelo(resultado.versaoModelo());

        Predicao salva = predicaoRepository.save(predicao);

        return PredicaoResponse.de(salva, false);
    }

    public RevisaoResponse solicitarRevisao(
            Long predicaoId,
            String motivo,
            AuthUser logado) {

        Predicao predicao = predicaoRepository.findById(predicaoId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Predição não encontrada."));

        // Somente o proprietário da predição pode solicitar revisão.
        if (!predicao.getUsuario().getId().equals(logado.id())) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Você não tem permissão para solicitar revisão desta predição.");
        }

        if (revisaoRepository.existsByPredicaoIdAndStatus(
                predicaoId, StatusRevisao.PENDENTE)) {

            throw new ConflitoException("Já existe uma revisão pendente para esta predição.");
        }

        RevisaoHumana revisao = new RevisaoHumana();
        revisao.setPredicao(predicao);
        revisao.setSolicitante(usuarioRepository.getReferenceById(logado.id()));
        revisao.setStatus(StatusRevisao.PENDENTE);
        revisao.setMotivo(motivo.trim());

        revisaoRepository.save(revisao);

        return new RevisaoResponse(
                predicaoId,
                StatusRevisao.PENDENTE,
                motivo.trim());
    }

    public Page<PredicaoResponse> listar(
            Long usuarioId,
            FaixaRisco faixaRisco,
            Instant inicio,
            Instant fim,
            Pageable pageable) {

        if (inicio != null && fim != null && inicio.isAfter(fim)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "A data inicial não pode ser posterior à data final.");
        }

        Specification<Predicao> filtro = (root, query, cb) -> {
            List<Predicate> condicoes = new ArrayList<>();

            if (usuarioId != null) {
                condicoes.add(
                        cb.equal(root.get("usuario").get("id"), usuarioId));
            }

            if (faixaRisco != null) {
                condicoes.add(
                        cb.equal(root.get("faixaRisco"), faixaRisco));
            }

            if (inicio != null) {
                condicoes.add(
                        cb.greaterThanOrEqualTo(root.get("criadoEm"), inicio));
            }

            if (fim != null) {
                condicoes.add(
                        cb.lessThanOrEqualTo(root.get("criadoEm"), fim));
            }

            return cb.and(condicoes.toArray(new Predicate[0]));
        };

        return predicaoRepository.findAll(filtro, pageable)
                .map(predicao -> PredicaoResponse.de(
                        predicao,
                        revisaoRepository.existsByPredicaoIdAndStatus(
                                predicao.getId(),
                                StatusRevisao.PENDENTE)));
    }
}
