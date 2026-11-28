package br.edu.unifsa.sinasc.modelo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

import br.edu.unifsa.sinasc.analise.RegistroAnalise;

/** DadosPredicao.de(RegistroAnalise): cada campo do registro vai para o campo certo. */
class DadosPredicaoTest {

    @Test
    void deConverteCadaCampoDoRegistroParaOCampoCerto() {
        // valores todos diferentes, para qualquer troca de campo aparecer no teste
        RegistroAnalise registro = new RegistroAnalise();
        registro.setFaixaEtaria("25-29");
        registro.setEscolaridade(4);
        registro.setEstadoCivil(5);
        registro.setTipoGravidez(2);
        registro.setMesPreNatal(7);
        registro.setGestacoesAnteriores(9);
        registro.setPartosNormais(3);
        registro.setPartosCesareos(1);
        registro.setFilhosVivos(6);
        registro.setPerdasFetais(0);

        DadosPredicao dados = DadosPredicao.de(registro);

        assertEquals("25-29", dados.faixaEtaria());
        assertEquals(4, dados.escolaridade());
        assertEquals(5, dados.estadoCivil());
        assertEquals(2, dados.tipoGravidez());
        assertEquals(7, dados.mesInicioPrenatal()); // no registro o campo se chama mesPreNatal
        assertEquals(9, dados.gestacoesAnteriores());
        assertEquals(3, dados.partosNormais());
        assertEquals(1, dados.partosCesareos());
        assertEquals(6, dados.filhosVivos());
        assertEquals(0, dados.perdasFetais());
    }

    @Test
    void camposOpcionaisNulosContinuamNulos() {
        RegistroAnalise registro = new RegistroAnalise();
        registro.setGestacoesAnteriores(0);
        registro.setPartosNormais(0);
        registro.setPartosCesareos(0);
        registro.setFilhosVivos(0);
        registro.setPerdasFetais(0);

        DadosPredicao dados = DadosPredicao.de(registro);

        assertNull(dados.faixaEtaria());
        assertNull(dados.escolaridade());
        assertNull(dados.estadoCivil());
        assertNull(dados.tipoGravidez());
        assertNull(dados.mesInicioPrenatal());
        assertEquals(0, dados.gestacoesAnteriores());
    }
}
