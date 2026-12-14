package br.com.chamadoti.infrastructure.persistence.repository;
import br.com.chamadoti.infrastructure.persistence.entity.RegraSlaEntity;
import java.util.*;
import org.springframework.data.jpa.repository.JpaRepository;
public interface RegraSlaJpaRepository extends JpaRepository<RegraSlaEntity,Long> {
    Optional<RegraSlaEntity> findByCategoriaIdAndPrioridade(Long categoriaId,String prioridade);
    List<RegraSlaEntity> findByCategoriaIdOrderByPrioridade(Long categoriaId);
}
