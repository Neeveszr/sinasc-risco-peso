package br.edu.unifsa.sinasc.api;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import com.fasterxml.jackson.databind.ObjectMapper;

import br.edu.unifsa.sinasc.model.Perfil;
import br.edu.unifsa.sinasc.model.Usuario;
import br.edu.unifsa.sinasc.repository.UsuarioRepository;
import br.edu.unifsa.sinasc.model.Predicao;

/**
 * Base dos testes de integração: sobe a API inteira (com segurança e JWT) em memória.
 * Os dados NÃO usam @Transactional de propósito: a auditoria de falhas grava em transação
 * própria, então o teste precisa de dados já confirmados (commit) no banco.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
public abstract class ApiTestBase {

    protected static final String SENHA = "senha12345";

    @Autowired
    protected MockMvc mockMvc;

    @Autowired
    protected JdbcTemplate jdbc;

    @Autowired
    protected UsuarioRepository usuarioRepository;

    @Autowired
    protected PasswordEncoder passwordEncoder;

    @Autowired
    protected ObjectMapper objectMapper;

    @BeforeEach
    void limparBanco() {
        jdbc.update("delete from revisao_humana");
        jdbc.update("delete from predicao");
        jdbc.update("delete from registro_analise");
        jdbc.update("delete from log_acesso");
        jdbc.update("delete from usuario");
    }

    protected Usuario criarUsuario(String email, Perfil perfil) {
        Usuario usuario = new Usuario();
        usuario.setNome("Usuario Teste");
        usuario.setEmail(email);
        usuario.setSenhaHash(passwordEncoder.encode(SENHA));
        usuario.setPerfil(perfil);
        usuario.setAtivo(true);
        return usuarioRepository.save(usuario);
    }

    protected ResultActions login(String email, String senha) throws Exception {
        return mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\",\"senha\":\"" + senha + "\"}"));
    }

    /** Faz login (esperando sucesso) e devolve o token JWT. */
    protected String token(String email, String senha) throws Exception {
        String corpo = login(email, senha)
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(corpo).get("token").asText();
    }

    /** Registros do log_acesso, lidos direto do banco (colunas: usuario_id, identificador, acao, recurso). */
    protected List<Map<String, Object>> logs() {
        return jdbc.queryForList(
                "select usuario_id, identificador, acao, recurso from log_acesso order by id");
    }
}