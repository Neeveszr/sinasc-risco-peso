package br.edu.unifsa.sinasc.analise;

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

import br.edu.unifsa.sinasc.analise.PredicaoDtos.PredicaoResponse;
import br.edu.unifsa.sinasc.modelo.DadosPredicao;
import br.edu.unifsa.sinasc.modelo.ModeloClient;
import br.edu.unifsa.sinasc.modelo.ResultadoModelo;
import br.edu.unifsa.sinasc.security.AuthUser;
import br.edu.unifsa.sinasc.usuario.UsuarioRepository;
import jakarta.persistence.criteria.Predicate;

@Service
public class PredicaoService {

    private final RegistroAnaliseService registroService;
    private final PredicaoRepository predicaoRepository;
    private final UsuarioRepository usuarioRepository;
    private final ModeloClient modeloClient;
    private final ObjectMapper objectMapper;

    public PredicaoService(
            RegistroAnaliseService registroService,
            PredicaoRepository predicaoRepository,
            UsuarioRepository usuarioRepository,
            ModeloClient modeloClient,
            ObjectMapper objectMapper) {

        this.registroService = registroService;
        this.predicaoRepository = predicaoRepository;
        this.usuarioRepository = usuarioRepository;
        this.modeloClient = modeloClient;
        this.objectMapper = objectMapper;
    }

    public PredicaoDtos.PredicaoResponse gerar(Long registroId, AuthUser logado) {

        // A busca também verifica se o usuário pode acessar o registro.
        RegistroAnalise registro = registroService.buscar(registroId, logado);

        // A chamada externa ocorre antes da transação de gravação do repository.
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

        
        return PredicaoDtos.PredicaoResponse.de(salva);
    }

    public Page<PredicaoDtos.PredicaoResponse> listar( 
            Long usuarioId,
            FaixaRisco faixaRisco,
            Instant inicio,
            Instant fim,
            Pageable pageable) {

        if (inicio != null && fim != null && inicio.isAfter(fim)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "A data inicial não pode ser posterior à data final."
            );
        }

        Specification<Predicao> filtro = (root, query, cb) -> {
            List<Predicate> condicoes = new ArrayList<>();

            if (usuarioId != null) {
                condicoes.add(
                        cb.equal(root.get("usuario").get("id"), usuarioId)
                );
            }

            if (faixaRisco != null) {
                condicoes.add(
                        cb.equal(root.get("faixaRisco"), faixaRisco)
                );
            }

            if (inicio != null) {
                condicoes.add(
                        cb.greaterThanOrEqualTo(root.get("criadoEm"), inicio)
                );
            }

            if (fim != null) {
                condicoes.add(
                        cb.lessThanOrEqualTo(root.get("criadoEm"), fim)
                );
            }

            return cb.and(condicoes.toArray(new Predicate[0]));
        };


        return predicaoRepository.findAll(filtro, pageable)
        .map(PredicaoDtos.PredicaoResponse::de); 
    }
}