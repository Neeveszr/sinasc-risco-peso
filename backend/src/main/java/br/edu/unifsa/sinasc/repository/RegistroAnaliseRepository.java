
package br.edu.unifsa.sinasc.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import br.edu.unifsa.sinasc.entity.RegistroAnalise;

public interface RegistroAnaliseRepository extends JpaRepository<RegistroAnalise, Long> {

    Page<RegistroAnalise> findByUsuarioId(Long usuarioId, Pageable pageable);
}
