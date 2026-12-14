package br.com.chamadoti.infrastructure.persistence.repository;
import br.com.chamadoti.infrastructure.persistence.entity.HistoricoEntity;
import org.springframework.data.jpa.repository.*;
public interface HistoricoJpaRepository extends JpaRepository<HistoricoEntity,Long>,JpaSpecificationExecutor<HistoricoEntity> {}
