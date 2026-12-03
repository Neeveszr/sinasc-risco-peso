package br.edu.unifsa.sinasc.repository;

import java.time.Instant;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import br.edu.unifsa.sinasc.model.FaixaRisco;
import br.edu.unifsa.sinasc.model.Predicao;

public interface PredicaoRepository extends JpaRepository<Predicao, Long> {

    boolean existsByRegistroAnaliseId(Long registroAnaliseId);

    /**
     * Histórico com filtros opcionais: usuário e faixa nulos não filtram. O período é sempre
     * informado (o service completa o que faltar), porque o PostgreSQL não aceita data nula aqui.
     */
    @Query("""
            SELECT p FROM Predicao p
            WHERE (:usuarioId IS NULL OR p.usuario.id = :usuarioId)
              AND (:faixaRisco IS NULL OR p.faixaRisco = :faixaRisco)
              AND p.criadoEm BETWEEN :inicio AND :fim
            """)
    Page<Predicao> buscar(@Param("usuarioId") Long usuarioId,
                          @Param("faixaRisco") FaixaRisco faixaRisco,
                          @Param("inicio") Instant inicio,
                          @Param("fim") Instant fim,
                          Pageable pageable);
}
