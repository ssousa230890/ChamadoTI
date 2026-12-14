package br.com.chamadoti.infrastructure.persistence.repository;
import br.com.chamadoti.infrastructure.persistence.entity.ArtigoEntity;
import org.springframework.data.jpa.repository.*;
public interface ArtigoJpaRepository extends JpaRepository<ArtigoEntity,Long>,JpaSpecificationExecutor<ArtigoEntity> {}
