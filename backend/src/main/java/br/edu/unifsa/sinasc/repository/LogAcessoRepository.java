package br.edu.unifsa.sinasc.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import br.edu.unifsa.sinasc.model.LogAcesso;

public interface LogAcessoRepository
        extends JpaRepository<LogAcesso, Long>, JpaSpecificationExecutor<LogAcesso> {
}
