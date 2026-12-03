
package br.edu.unifsa.sinasc.api;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;

import br.edu.unifsa.sinasc.model.FaixaRisco;
import br.edu.unifsa.sinasc.dto.DadosPredicao;
import br.edu.unifsa.sinasc.model.Direcao;
import br.edu.unifsa.sinasc.dto.FatorExplicacao;
import br.edu.unifsa.sinasc.service.ModeloClient;
import br.edu.unifsa.sinasc.dto.ResultadoModelo;
import br.edu.unifsa.sinasc.model.Perfil;
import br.edu.unifsa.sinasc.model.Predicao;

class PredicaoTest extends ApiTestBase {

    @MockBean
    private ModeloClient modeloClient;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private static final String REGISTRO_VALIDO = """
    {
        "faixaEtaria": "25-29",
        "estadoCivil": 5,
        "escolaridade": 3,
        "tipoGravidez": 1,
        "gestacoesAnteriores": 2,
        "partosNormais": 1,
        "partosCesareos": 0,
        "filhosVivos": 1,
        "perdasFetais": 0,
        "mesInicioPrenatal": 2
    }
    """;

    private void configurarModelo() {
        when(modeloClient.prever(any(DadosPredicao.class)))
                .thenReturn(new ResultadoModelo(
                        0.82,
                        FaixaRisco.ALTO,
                        List.of(
                                new FatorExplicacao(
                                        "faixaEtaria",
                                        "Faixa etária",
                                        "25-29",
                                        0.35,
                                        Direcao.AUMENTA)),
                        "v1"));
    }

    private String criarRegistro(String token) throws Exception {
        return mockMvc.perform(post("/api/registros")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(REGISTRO_VALIDO))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();
    }

    private Long criarPredicao(String token) throws Exception {
        configurarModelo();

        String registroJson = criarRegistro(token);
        Long registroId = objectMapper.readTree(registroJson)
                .get("id").asLong();

        String resposta = mockMvc.perform(post(
                        "/api/registros/{registroId}/predicoes", registroId)
                .header("Authorization", "Bearer " + token))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();

        return objectMapper.readTree(resposta).get("id").asLong();
    }

    private String solicitarRevisao(String token, Long predicaoId, String motivo)
            throws Exception {
        return mockMvc.perform(post("/api/predicoes/{id}/revisao", predicaoId)
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(
                        Map.of("motivo", motivo))))
                .andReturn()
                .getResponse()
                .getContentAsString();
    }

    @Test
    void deveGerarPredicaoComSucesso() throws Exception {
        criarUsuario("operador@teste.com", Perfil.OPERADOR);
        String token = token("operador@teste.com", SENHA);

        configurarModelo();

        String registroJson = criarRegistro(token);
        Long registroId = objectMapper.readTree(registroJson)
                .get("id").asLong();

        mockMvc.perform(post(
                        "/api/registros/{registroId}/predicoes", registroId)
                .header("Authorization", "Bearer " + token))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.registroAnaliseId").value(registroId))
                .andExpect(jsonPath("$.faixaRisco").value("ALTO"))
                .andExpect(jsonPath("$.versaoModelo").value("v1"))
                .andExpect(jsonPath("$.revisaoSolicitada").value(false))
                .andExpect(jsonPath("$.fatores[0].campo").value("faixaEtaria"));
    }

    /** A auditoria é feita pelos services: criar o registro e gerar a predição deixam um registro cada. */
    @Test
    void criarRegistroEGerarPredicaoFicamNaAuditoria() throws Exception {
        criarUsuario("operador@teste.com", Perfil.OPERADOR);
        String token = token("operador@teste.com", SENHA);

        Long predicaoId = criarPredicao(token);

        List<String> acoes = logs().stream().map(log -> (String) log.get("acao")).toList();
        org.junit.jupiter.api.Assertions.assertEquals(List.of("LOGIN", "REGISTRO_CRIAR", "PREDICAO_CRIAR"), acoes);
        org.junit.jupiter.api.Assertions.assertEquals("predicao/" + predicaoId, logs().get(2).get("recurso"));
    }

    @Test
    void deveSolicitarRevisaoComSucessoEAuditar() throws Exception {
        criarUsuario("operador@teste.com", Perfil.OPERADOR);
        String token = token("operador@teste.com", SENHA);

        Long predicaoId = criarPredicao(token);
        String motivo = "Solicito revisão dos dados e do resultado.";

        mockMvc.perform(post("/api/predicoes/{id}/revisao", predicaoId)
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(
                        Map.of("motivo", motivo))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.predicaoId").value(predicaoId))
                .andExpect(jsonPath("$.status").value("PENDENTE"))
                .andExpect(jsonPath("$.motivo").value(motivo));

        Integer quantidade = jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*)
                FROM log_acesso
                WHERE acao = ?
                  AND recurso = ?
                """,
                Integer.class,
                "REVISAO_SOLICITAR",
                "predicao/" + predicaoId);

        org.junit.jupiter.api.Assertions.assertEquals(1, quantidade);
    }

    @Test
    void naoDevePermitirDuasRevisoesPendentes() throws Exception {
        criarUsuario("operador@teste.com", Perfil.OPERADOR);
        String token = token("operador@teste.com", SENHA);

        Long predicaoId = criarPredicao(token);

        mockMvc.perform(post("/api/predicoes/{id}/revisao", predicaoId)
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                {"motivo":"Primeira solicitação"}
                """))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/predicoes/{id}/revisao", predicaoId)
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                {"motivo":"Segunda solicitação"}
                """))
                .andExpect(status().isConflict());
    }

    @Test
    void naoDevePermitirRevisaoDePredicaoDeOutroOperador() throws Exception {
        criarUsuario("operador1@teste.com", Perfil.OPERADOR);
        criarUsuario("operador2@teste.com", Perfil.OPERADOR);

        String token1 = token("operador1@teste.com", SENHA);
        String token2 = token("operador2@teste.com", SENHA);

        Long predicaoId = criarPredicao(token1);

        mockMvc.perform(post("/api/predicoes/{id}/revisao", predicaoId)
                .header("Authorization", "Bearer " + token2)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                {"motivo":"Tentativa de revisão por outro operador"}
                """))
                .andExpect(status().isForbidden());
    }

    @Test
    void deveRetornar404ParaPredicaoInexistente() throws Exception {
        criarUsuario("operador@teste.com", Perfil.OPERADOR);
        String token = token("operador@teste.com", SENHA);

        mockMvc.perform(post("/api/predicoes/{id}/revisao", 999999L)
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                {"motivo":"Solicito revisão"}
                """))
                .andExpect(status().isNotFound());
    }

    @Test
    void naoDevePermitirMotivoEmBranco() throws Exception {
        criarUsuario("operador@teste.com", Perfil.OPERADOR);
        String token = token("operador@teste.com", SENHA);

        Long predicaoId = criarPredicao(token);

        mockMvc.perform(post("/api/predicoes/{id}/revisao", predicaoId)
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                {"motivo":"   "}
                """))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.erros[0].campo").value("motivo"));
    }
}
