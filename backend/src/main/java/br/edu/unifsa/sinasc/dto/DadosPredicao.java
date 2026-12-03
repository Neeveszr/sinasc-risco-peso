package br.edu.unifsa.sinasc.dto;

import br.edu.unifsa.sinasc.service.ModeloClient;
import br.edu.unifsa.sinasc.model.RegistroAnalise;

/**
 * Dados do pré-natal que o back-end envia ao serviço de IA, com os nomes em camelCase que o front usa
 * (governanca/saida/06_contrato_entrada_api.json). O {@link ModeloClient} converte para os nomes do SINASC.
 * <p>
 * Este record NÃO valida nada: a validação da entrada é feita uma única vez, no RegistroRequest
 * (pacote dto). Para montar os dados a partir de um registro já salvo, use {@link #de(RegistroAnalise)}.
 * <p>
 * Campos opcionais aceitam null (null = ignorado; em mesInicioPrenatal, null = pré-natal não iniciado
 * ou não informado).
 */
public record DadosPredicao(
        String faixaEtaria,
        Integer escolaridade,
        Integer estadoCivil,
        Integer tipoGravidez,
        Integer mesInicioPrenatal,
        Integer gestacoesAnteriores,
        Integer partosNormais,
        Integer partosCesareos,
        Integer filhosVivos,
        Integer perdasFetais) {

    /** Monta os dados para o serviço de IA a partir de um registro de análise (mesPreNatal vira mesInicioPrenatal). */
    public static DadosPredicao de(RegistroAnalise registro) {
        return new DadosPredicao(
                registro.getFaixaEtaria(),
                registro.getEscolaridade(),
                registro.getEstadoCivil(),
                registro.getTipoGravidez(),
                registro.getMesPreNatal(),
                registro.getGestacoesAnteriores(),
                registro.getPartosNormais(),
                registro.getPartosCesareos(),
                registro.getFilhosVivos(),
                registro.getPerdasFetais());
    }
}
