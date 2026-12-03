package br.edu.unifsa.sinasc.service;

import java.util.Locale;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.edu.unifsa.sinasc.dto.UsuarioDtos.UsuarioAtualizarRequest;
import br.edu.unifsa.sinasc.dto.UsuarioDtos.UsuarioCriarRequest;
import br.edu.unifsa.sinasc.dto.UsuarioDtos.UsuarioResponse;
import br.edu.unifsa.sinasc.exception.ConflitoException;
import br.edu.unifsa.sinasc.exception.RecursoNaoEncontradoException;
import br.edu.unifsa.sinasc.model.Perfil;
import br.edu.unifsa.sinasc.model.Usuario;
import br.edu.unifsa.sinasc.repository.UsuarioRepository;
import br.edu.unifsa.sinasc.security.AuthUser;

@Service
public class UsuarioService {

    private final UsuarioRepository repository;
    private final PasswordEncoder passwordEncoder;
    private final AuditoriaService auditoriaService;

    public UsuarioService(UsuarioRepository repository, PasswordEncoder passwordEncoder,
                          AuditoriaService auditoriaService) {
        this.repository = repository;
        this.passwordEncoder = passwordEncoder;
        this.auditoriaService = auditoriaService;
    }

    /** Cadastro feito por um gestor/auditor, que escolhe o perfil. */
    @Transactional
    public UsuarioResponse criar(UsuarioCriarRequest dados, AuthUser logado) {
        Usuario criado = novoUsuario(dados.nome(), dados.email(), dados.senha(), dados.perfil());
        auditoriaService.registrar(logado.id(), "USUARIO_CRIAR", "usuario/" + criado.getId());
        return UsuarioResponse.de(criado);
    }

    /** Primeiro gestor, criado na inicialização a partir de ADMIN_EMAIL e ADMIN_PASSWORD (sem usuário logado). */
    @Transactional
    public void criarGestorInicial(String email, String senha) {
        novoUsuario("Administrador", email, senha, Perfil.GESTOR_AUDITOR);
    }

    @Transactional(readOnly = true)
    public Page<UsuarioResponse> listar(Pageable pageable) {
        return repository.findAll(pageable).map(UsuarioResponse::de);
    }

    @Transactional(readOnly = true)
    public UsuarioResponse buscar(Long id) {
        return UsuarioResponse.de(carregar(id));
    }

    @Transactional
    public UsuarioResponse atualizar(Long id, UsuarioAtualizarRequest dados, AuthUser logado) {
        Usuario usuario = carregar(id);
        String novoEmail = normalizar(dados.email());
        if (!novoEmail.equalsIgnoreCase(usuario.getEmail()) && repository.existsByEmailIgnoreCase(novoEmail)) {
            throw new ConflitoException("Já existe um usuário com este e-mail");
        }
        if (!dados.ativo() && usuario.getId().equals(logado.id())) {
            throw new ConflitoException("Você não pode desativar a própria conta");
        }
        usuario.setNome(dados.nome().trim());
        usuario.setEmail(novoEmail);
        usuario.setAtivo(dados.ativo());
        if (dados.senha() != null) {
            usuario.setSenhaHash(passwordEncoder.encode(dados.senha()));
        }
        Usuario salvo = repository.save(usuario);
        auditoriaService.registrar(logado.id(), "USUARIO_ATUALIZAR", "usuario/" + id);
        return UsuarioResponse.de(salvo);
    }

    /**
     * Só um gestor/auditor chega aqui (ver controller). Como ele não pode rebaixar a si mesmo,
     * sempre sobra pelo menos um gestor ativo.
     */
    @Transactional
    public UsuarioResponse alterarPerfil(Long id, Perfil novoPerfil, AuthUser logado) {
        Usuario usuario = carregar(id);
        if (usuario.getId().equals(logado.id()) && usuario.getPerfil() != novoPerfil) {
            throw new ConflitoException("Você não pode alterar o próprio perfil");
        }
        usuario.setPerfil(novoPerfil);
        Usuario salvo = repository.save(usuario);
        auditoriaService.registrar(logado.id(), "USUARIO_PERFIL", "usuario/" + id);
        return UsuarioResponse.de(salvo);
    }

    /** DELETE é lógico: a conta fica inativa, porque o histórico e a auditoria referenciam o usuário. */
    @Transactional
    public void desativar(Long id, AuthUser logado) {
        Usuario usuario = carregar(id);
        if (usuario.getId().equals(logado.id())) {
            throw new ConflitoException("Você não pode desativar a própria conta");
        }
        usuario.setAtivo(false);
        repository.save(usuario);
        auditoriaService.registrar(logado.id(), "USUARIO_DESATIVAR", "usuario/" + id);
    }

    private Usuario novoUsuario(String nome, String email, String senha, Perfil perfil) {
        String emailNormalizado = normalizar(email);
        if (repository.existsByEmailIgnoreCase(emailNormalizado)) {
            throw new ConflitoException("Já existe um usuário com este e-mail");
        }
        Usuario usuario = new Usuario();
        usuario.setNome(nome.trim());
        usuario.setEmail(emailNormalizado);
        usuario.setSenhaHash(passwordEncoder.encode(senha));
        usuario.setPerfil(perfil);
        usuario.setAtivo(true);
        return repository.save(usuario);
    }

    private Usuario carregar(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Usuário " + id + " não encontrado"));
    }

    private static String normalizar(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
