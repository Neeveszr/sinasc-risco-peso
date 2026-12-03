package br.edu.unifsa.sinasc.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;

import br.edu.unifsa.sinasc.entity.FaixaRisco;
import br.edu.unifsa.sinasc.modelo.DadosPredicao;
import br.edu.unifsa.sinasc.modelo.Direcao;
import br.edu.unifsa.sinasc.modelo.FatorExplicacao;
import br.edu.unifsa.sinasc.modelo.ModeloClient;
import br.edu.unifsa.sinasc.modelo.ResultadoModelo;
import br.edu.unifsa.sinasc.entity.Perfil;
import br.edu.unifsa.sinasc.entity.Predicao;

/** Fila de revisões do gestor/auditor e listagem do histórico de predições. */
class RevisaoTest extends ApiTestBase {

    private static final String REGISTRO = """
            {"faixaEtaria": "25-29", "estadoCivil": 5, "escolaridade": 3, "tipoGravidez": 1,
             "gestacoesAnteriores": 2, "partosNormais": 1, "partosCesareos": 0, "filhosVivos": 1,
             "perdasFetais": 0, "mesInicioPrenatal": 2}
            """;

    @MockBean
    private ModeloClient modeloClient;

    private String operador;
    private String gestor;

    @BeforeEach
    void preparar() throws Exception {
        criarUsuario("operador@teste.com", Perfil.OPERADOR);
        criarUsuario("gestor@teste.com", Perfil.GESTOR_AUDITOR);
        operador = token("operador@teste.com", SENHA);
        gestor = token("gestor@teste.com", SENHA);
    }

    private Long predicao(FaixaRisco faixa, double score) throws Exception {
        when(modeloClient.prever(any(DadosPredicao.class))).thenReturn(new ResultadoModelo(
                score, faixa, List.of(new FatorExplicacao("tipoGravidez", "Tipo de gravidez", 1, 0.1, Direcao.REDUZ)), "1.0.0"));
        String registro = mockMvc.perform(post("/api/registros")
                        .header("Authorization", "Bearer " + operador)
                        .contentType(MediaType.APPLICATION_JSON).content(REGISTRO))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        String resposta = mockMvc.perform(post("/api/registros/{id}/predicoes",
                                objectMapper.readTree(registro).get("id").asLong())
                        .header("Authorization", "Bearer " + operador))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(resposta).get("id").asLong();
    }

    private void pedirRevisao(Long predicaoId) throws Exception {
        mockMvc.perform(post("/api/predicoes/{id}/revisao", predicaoId)
                        .header("Authorization", "Bearer " + operador)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("motivo", "Resultado diferente da avaliação"))))
                .andExpect(status().isCreated());
    }

    private Long idDaRevisaoPendente() throws Exception {
        String pagina = mockMvc.perform(get("/api/revisoes").param("status", "PENDENTE")
                        .header("Authorization", "Bearer " + gestor))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(pagina).get("content").get(0).get("id").asLong();
    }

    private String parecer(String texto) throws Exception {
        return objectMapper.writeValueAsString(Map.of("parecer", texto));
    }

    @Test
    void gestorVeAFilaERespondeOPedido() throws Exception {
        Long predicaoId = predicao(FaixaRisco.ALTO, 0.82);
        pedirRevisao(predicaoId);

        mockMvc.perform(get("/api/revisoes").param("status", "PENDENTE")
                        .header("Authorization", "Bearer " + gestor))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].predicaoId").value(predicaoId))
                .andExpect(jsonPath("$.content[0].motivo").value("Resultado diferente da avaliação"))
                .andExpect(jsonPath("$.content[0].faixaRisco").value("ALTO"))
                .andExpect(jsonPath("$.content[0].status").value("PENDENTE"));

        Long revisaoId = idDaRevisaoPendente();
        mockMvc.perform(put("/api/revisoes/{id}/conclusao", revisaoId)
                        .header("Authorization", "Bearer " + gestor)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(parecer("  Mantido: conferido com a equipe.  ")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CONCLUIDA"))
                .andExpect(jsonPath("$.parecer").value("Mantido: conferido com a equipe."))
                .andExpect(jsonPath("$.revisorId").isNumber())
                .andExpect(jsonPath("$.concluidaEm").isNotEmpty());

        assertThat(logs()).anySatisfy(log -> {
            assertThat(log.get("acao")).isEqualTo("REVISAO_CONCLUIR");
            assertThat(log.get("recurso")).isEqualTo("revisao/" + revisaoId);
        });

        // Concluída: sai da fila de pendentes e a predição deixa de aparecer com revisão pendente.
        mockMvc.perform(get("/api/revisoes").param("status", "PENDENTE")
                        .header("Authorization", "Bearer " + gestor))
                .andExpect(jsonPath("$.totalElements").value(0));
        mockMvc.perform(get("/api/predicoes").header("Authorization", "Bearer " + gestor))
                .andExpect(jsonPath("$.content[0].revisaoSolicitada").value(false));

        // Depois de respondido, o operador pode pedir uma nova revisão.
        pedirRevisao(predicaoId);
    }

    @Test
    void naoRespondeDuasVezesNemSemParecer() throws Exception {
        pedirRevisao(predicao(FaixaRisco.MEDIO, 0.47));
        Long revisaoId = idDaRevisaoPendente();

        mockMvc.perform(put("/api/revisoes/{id}/conclusao", revisaoId)
                        .header("Authorization", "Bearer " + gestor)
                        .contentType(MediaType.APPLICATION_JSON).content(parecer("   ")))
                .andExpect(status().isUnprocessableEntity());

        mockMvc.perform(put("/api/revisoes/{id}/conclusao", revisaoId)
                        .header("Authorization", "Bearer " + gestor)
                        .contentType(MediaType.APPLICATION_JSON).content(parecer("Revisado")))
                .andExpect(status().isOk());

        mockMvc.perform(put("/api/revisoes/{id}/conclusao", revisaoId)
                        .header("Authorization", "Bearer " + gestor)
                        .contentType(MediaType.APPLICATION_JSON).content(parecer("De novo")))
                .andExpect(status().isConflict());

        mockMvc.perform(put("/api/revisoes/{id}/conclusao", 99999)
                        .header("Authorization", "Bearer " + gestor)
                        .contentType(MediaType.APPLICATION_JSON).content(parecer("x")))
                .andExpect(status().isNotFound());
    }

    @Test
    void operadorNaoAcessaAFilaNemResponde() throws Exception {
        pedirRevisao(predicao(FaixaRisco.ALTO, 0.82));
        Long revisaoId = idDaRevisaoPendente();

        mockMvc.perform(get("/api/revisoes").header("Authorization", "Bearer " + operador))
                .andExpect(status().isForbidden());
        mockMvc.perform(put("/api/revisoes/{id}/conclusao", revisaoId)
                        .header("Authorization", "Bearer " + operador)
                        .contentType(MediaType.APPLICATION_JSON).content(parecer("x")))
                .andExpect(status().isForbidden());
    }

    @Test
    void historicoDePredicoesFiltraESoGestorVe() throws Exception {
        Long alta = predicao(FaixaRisco.ALTO, 0.82);
        predicao(FaixaRisco.BAIXO, 0.30);
        pedirRevisao(alta);

        mockMvc.perform(get("/api/predicoes").header("Authorization", "Bearer " + gestor))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2));

        mockMvc.perform(get("/api/predicoes").param("faixaRisco", "ALTO")
                        .header("Authorization", "Bearer " + gestor))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].id").value(alta))
                .andExpect(jsonPath("$.content[0].revisaoSolicitada").value(true));

        mockMvc.perform(get("/api/predicoes").param("inicio", "2000-01-01T00:00:00Z").param("fim", "2000-01-02T00:00:00Z")
                        .header("Authorization", "Bearer " + gestor))
                .andExpect(jsonPath("$.totalElements").value(0));

        mockMvc.perform(get("/api/predicoes").param("inicio", "2030-01-02T00:00:00Z").param("fim", "2030-01-01T00:00:00Z")
                        .header("Authorization", "Bearer " + gestor))
                .andExpect(status().isBadRequest());

        mockMvc.perform(get("/api/predicoes").header("Authorization", "Bearer " + operador))
                .andExpect(status().isForbidden());
    }
}
