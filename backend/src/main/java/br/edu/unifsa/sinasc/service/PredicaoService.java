package br.edu.unifsa.sinasc.service;

import java.time.Instant;
import java.util.HashSet;
import java.util.Set;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.fasterxml.jackson.databind.ObjectMapper;

import br.edu.unifsa.sinasc.dto.DadosPredicao;
import br.edu.unifsa.sinasc.dto.PredicaoDtos.PredicaoResponse;
import br.edu.unifsa.sinasc.dto.ResultadoModelo;
import br.edu.unifsa.sinasc.exception.RequisicaoInvalidaException;
import br.edu.unifsa.sinasc.model.FaixaRisco;
import br.edu.unifsa.sinasc.model.Predicao;
import br.edu.unifsa.sinasc.model.RegistroAnalise;
import br.edu.unifsa.sinasc.model.StatusRevisao;
import br.edu.unifsa.sinasc.repository.PredicaoRepository;
import br.edu.unifsa.sinasc.repository.RevisaoHumanaRepository;
import br.edu.unifsa.sinasc.repository.UsuarioRepository;
import br.edu.unifsa.sinasc.security.AuthUser;

@Service
public class PredicaoService {

    /** Usado quando o filtro não traz data final: qualquer predição fica antes disso. */
    private static final Instant SEM_DATA_FINAL = Instant.parse("3000-01-01T00:00:00Z");

    private final RegistroAnaliseService registroService;
    private final PredicaoRepository predicaoRepository;
    private final RevisaoHumanaRepository revisaoRepository;
    private final UsuarioRepository usuarioRepository;
    private final ModeloClient modeloClient;
    private final AuditoriaService auditoriaService;
    private final ObjectMapper objectMapper;

    public PredicaoService(
            RegistroAnaliseService registroService,
            PredicaoRepository predicaoRepository,
            RevisaoHumanaRepository revisaoRepository,
            UsuarioRepository usuarioRepository,
            ModeloClient modeloClient,
            AuditoriaService auditoriaService,
            ObjectMapper objectMapper) {
        this.registroService = registroService;
        this.predicaoRepository = predicaoRepository;
        this.revisaoRepository = revisaoRepository;
        this.usuarioRepository = usuarioRepository;
        this.modeloClient = modeloClient;
        this.auditoriaService = auditoriaService;
        this.objectMapper = objectMapper;
    }

    /**
     * Chama o serviço de IA e grava o resultado. Sem @Transactional de propósito: a chamada ao
     * modelo pode levar dezenas de segundos, e o banco não fica com uma conexão presa esperando.
     */
    public PredicaoResponse gerar(Long registroId, AuthUser logado) {
        // A busca também verifica se o usuário pode acessar o registro.
        RegistroAnalise registro = registroService.carregar(registroId, logado);
        ResultadoModelo resultado = modeloClient.prever(DadosPredicao.de(registro));

        Predicao predicao = new Predicao();
        predicao.setRegistroAnalise(registro);
        predicao.setUsuario(usuarioRepository.getReferenceById(logado.id()));
        predicao.setScore(resultado.score());
        predicao.setFaixaRisco(resultado.faixaRisco());
        predicao.setFatoresShap(objectMapper.valueToTree(resultado.fatores()));
        predicao.setVersaoModelo(resultado.versaoModelo());
        Predicao salva = predicaoRepository.save(predicao);

        auditoriaService.registrar(logado.id(), "PREDICAO_CRIAR", "predicao/" + salva.getId());
        return PredicaoResponse.de(salva, false);
    }

    /** Histórico para o gestor/auditor, com filtros opcionais. */
    @Transactional(readOnly = true)
    public Page<PredicaoResponse> listar(Long usuarioId, FaixaRisco faixaRisco, Instant inicio, Instant fim,
                                         Pageable pageable) {
        if (inicio != null && fim != null && inicio.isAfter(fim)) {
            throw new RequisicaoInvalidaException("A data inicial não pode ser posterior à data final.");
        }
        Page<Predicao> pagina = predicaoRepository.buscar(usuarioId, faixaRisco,
                inicio != null ? inicio : Instant.EPOCH,
                fim != null ? fim : SEM_DATA_FINAL,
                pageable);

        // Uma consulta só para saber quais predições da página têm revisão pendente.
        Set<Long> comRevisaoPendente = pagina.isEmpty()
                ? Set.of()
                : new HashSet<>(revisaoRepository.predicoesComRevisao(
                        pagina.map(Predicao::getId).getContent(), StatusRevisao.PENDENTE));
        return pagina.map(p -> PredicaoResponse.de(p, comRevisaoPendente.contains(p.getId())));
    }
}
