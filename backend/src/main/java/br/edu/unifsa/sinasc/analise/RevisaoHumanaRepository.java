package br.edu.unifsa.sinasc.analise;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RevisaoHumanaRepository extends JpaRepository<RevisaoHumana, Long> {

    boolean existsByPredicaoIdAndStatus(Long predicaoId, StatusRevisao status);

    Page<RevisaoHumana> findByStatus(StatusRevisao status, Pageable pageable);
}
