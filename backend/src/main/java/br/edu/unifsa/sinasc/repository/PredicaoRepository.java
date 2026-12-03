package br.edu.unifsa.sinasc.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import br.edu.unifsa.sinasc.entity.Predicao;

public interface PredicaoRepository
        extends JpaRepository<Predicao, Long>,
                JpaSpecificationExecutor<Predicao> {

    boolean existsByRegistroAnaliseId(Long registroAnaliseId);
}
