package br.edu.unifsa.sinasc.analise;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface PredicaoRepository
        extends JpaRepository<Predicao, Long>,
                JpaSpecificationExecutor<Predicao> {

    List<Predicao> findByRegistroAnaliseIdOrderByCriadoEmDesc(Long registroAnaliseId);

    List<Predicao> findByUsuarioId(Long usuarioId);

    boolean existsByRegistroAnaliseId(Long registroAnaliseId);
}