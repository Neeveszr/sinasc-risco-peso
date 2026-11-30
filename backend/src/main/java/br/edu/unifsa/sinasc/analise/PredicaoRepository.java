package br.edu.unifsa.sinasc.analise;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface PredicaoRepository
        extends JpaRepository<Predicao, Long>,
                JpaSpecificationExecutor<Predicao> {

    boolean existsByRegistroAnaliseId(Long registroAnaliseId);
}
