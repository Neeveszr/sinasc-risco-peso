package br.edu.unifsa.sinasc.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.edu.unifsa.sinasc.dto.RegistroAnaliseDtos.RegistroRequest;
import br.edu.unifsa.sinasc.dto.RegistroAnaliseDtos.RegistroResponse;
import br.edu.unifsa.sinasc.exception.ConflitoException;
import br.edu.unifsa.sinasc.exception.RecursoNaoEncontradoException;
import br.edu.unifsa.sinasc.exception.RegraNegocioException;
import br.edu.unifsa.sinasc.model.Perfil;
import br.edu.unifsa.sinasc.model.RegistroAnalise;
import br.edu.unifsa.sinasc.repository.PredicaoRepository;
import br.edu.unifsa.sinasc.repository.RegistroAnaliseRepository;
import br.edu.unifsa.sinasc.repository.UsuarioRepository;
import br.edu.unifsa.sinasc.security.AuthUser;

@Service
public class RegistroAnaliseService {

    private final RegistroAnaliseRepository registroRepository;
    private final PredicaoRepository predicaoRepository;
    private final UsuarioRepository usuarioRepository;
    private final AuditoriaService auditoriaService;

    public RegistroAnaliseService(
            RegistroAnaliseRepository registroRepository,
            PredicaoRepository predicaoRepository,
            UsuarioRepository usuarioRepository,
            AuditoriaService auditoriaService) {
        this.registroRepository = registroRepository;
        this.predicaoRepository = predicaoRepository;
        this.usuarioRepository = usuarioRepository;
        this.auditoriaService = auditoriaService;
    }

    /** O operador vê só os próprios registros; o gestor vê todos. */
    @Transactional(readOnly = true)
    public Page<RegistroResponse> listar(AuthUser logado, Pageable pageable) {
        Page<RegistroAnalise> pagina = ehGestor(logado)
                ? registroRepository.findAll(pageable)
                : registroRepository.findByUsuarioId(logado.id(), pageable);
        return pagina.map(RegistroResponse::de);
    }

    @Transactional(readOnly = true)
    public RegistroResponse buscar(Long id, AuthUser logado) {
        return RegistroResponse.de(carregar(id, logado));
    }

    @Transactional
    public RegistroResponse criar(RegistroRequest dados, AuthUser logado) {
        validarPartos(dados);
        RegistroAnalise registro = new RegistroAnalise();
        registro.setUsuario(usuarioRepository.getReferenceById(logado.id()));
        preencherDados(registro, dados);
        RegistroAnalise salvo = registroRepository.save(registro);
        auditoriaService.registrar(logado.id(), "REGISTRO_CRIAR", "registro_analise/" + salvo.getId());
        return RegistroResponse.de(salvo);
    }

    @Transactional
    public RegistroResponse atualizar(Long id, RegistroRequest dados, AuthUser logado) {
        RegistroAnalise registro = carregarSemPredicao(id, logado, "atualizar");
        validarPartos(dados);
        preencherDados(registro, dados);
        RegistroAnalise salvo = registroRepository.save(registro);
        auditoriaService.registrar(logado.id(), "REGISTRO_ATUALIZAR", "registro_analise/" + id);
        return RegistroResponse.de(salvo);
    }

    @Transactional
    public void excluir(Long id, AuthUser logado) {
        RegistroAnalise registro = carregarSemPredicao(id, logado, "excluir");
        registroRepository.delete(registro);
        auditoriaService.registrar(logado.id(), "REGISTRO_EXCLUIR", "registro_analise/" + id);
    }

    /**
     * Busca o registro já conferindo o acesso: registro de outro operador responde 404, para não
     * revelar que ele existe. Usado também pelo PredicaoService, que precisa da entidade.
     */
    @Transactional(readOnly = true)
    public RegistroAnalise carregar(Long id, AuthUser logado) {
        RegistroAnalise registro = registroRepository.findById(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Registro de análise " + id + " não encontrado"));
        if (!ehGestor(logado) && !registro.getUsuario().getId().equals(logado.id())) {
            throw new RecursoNaoEncontradoException("Registro de análise não encontrado");
        }
        return registro;
    }

    /** O histórico não pode mudar: registro que já tem predição não é alterado nem excluído. */
    private RegistroAnalise carregarSemPredicao(Long id, AuthUser logado, String operacao) {
        RegistroAnalise registro = carregar(id, logado);
        if (predicaoRepository.existsByRegistroAnaliseId(id)) {
            throw new ConflitoException(
                    "Não é possível " + operacao + " um registro que possui predições associadas");
        }
        return registro;
    }

    private static boolean ehGestor(AuthUser logado) {
        return logado.perfil() == Perfil.GESTOR_AUDITOR;
    }

    /** Os campos já chegam preenchidos (@NotNull no RegistroRequest); aqui fica só a regra entre eles. */
    private static void validarPartos(RegistroRequest dados) {
        if (dados.partosNormais() + dados.partosCesareos() > dados.gestacoesAnteriores()) {
            throw new RegraNegocioException(
                    "A soma de partos normais e cesáreos não pode ultrapassar as gestações anteriores");
        }
    }

    private static void preencherDados(RegistroAnalise registro, RegistroRequest dados) {
        registro.setFaixaEtaria(dados.faixaEtaria());
        registro.setEstadoCivil(dados.estadoCivil());
        registro.setEscolaridade(dados.escolaridade());
        registro.setTipoGravidez(dados.tipoGravidez());
        registro.setGestacoesAnteriores(dados.gestacoesAnteriores());
        registro.setPartosNormais(dados.partosNormais());
        registro.setPartosCesareos(dados.partosCesareos());
        registro.setFilhosVivos(dados.filhosVivos());
        registro.setPerdasFetais(dados.perdasFetais());
        registro.setMesInicioPrenatal(dados.mesInicioPrenatal());
    }
}
