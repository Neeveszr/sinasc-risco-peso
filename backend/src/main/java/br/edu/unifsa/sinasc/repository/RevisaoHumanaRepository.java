package br.edu.unifsa.sinasc.repository;

import java.util.Collection;
import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import br.edu.unifsa.sinasc.model.RevisaoHumana;
import br.edu.unifsa.sinasc.model.StatusRevisao;

public interface RevisaoHumanaRepository extends JpaRepository<RevisaoHumana, Long> {

    boolean existsByPredicaoIdAndStatus(Long predicaoId, StatusRevisao status);

    Page<RevisaoHumana> findByStatus(StatusRevisao status, Pageable pageable);

    /** Das predições informadas, quais têm revisão na situação pedida (uma consulta para a página toda). */
    @Query("""
            SELECT DISTINCT r.predicao.id FROM RevisaoHumana r
            WHERE r.predicao.id IN :predicaoIds AND r.status = :status
            """)
    List<Long> predicoesComRevisao(@Param("predicaoIds") Collection<Long> predicaoIds,
                                   @Param("status") StatusRevisao status);
}
