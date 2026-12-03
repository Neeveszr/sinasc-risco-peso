package br.edu.unifsa.sinasc.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import br.edu.unifsa.sinasc.model.LogAcesso;

public interface LogAcessoRepository extends JpaRepository<LogAcesso, Long> {

    /** Filtros opcionais: o que vier nulo não filtra. */
    @Query("""
            SELECT l FROM LogAcesso l
            WHERE (:usuarioId IS NULL OR l.usuario.id = :usuarioId)
              AND (:acao IS NULL OR l.acao = :acao)
            """)
    Page<LogAcesso> buscar(@Param("usuarioId") Long usuarioId,
                           @Param("acao") String acao,
                           Pageable pageable);
}
