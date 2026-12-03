package br.edu.unifsa.sinasc.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import br.edu.unifsa.sinasc.entity.RevisaoHumana;
import br.edu.unifsa.sinasc.entity.StatusRevisao;

public interface RevisaoHumanaRepository extends JpaRepository<RevisaoHumana, Long> {

    boolean existsByPredicaoIdAndStatus(Long predicaoId, StatusRevisao status);

    Page<RevisaoHumana> findByStatus(StatusRevisao status, Pageable pageable);
}
