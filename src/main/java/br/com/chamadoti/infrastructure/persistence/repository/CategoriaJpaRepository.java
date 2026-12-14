package br.com.chamadoti.infrastructure.persistence.repository;

import br.com.chamadoti.infrastructure.persistence.entity.CategoriaEntity;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CategoriaJpaRepository extends JpaRepository<CategoriaEntity, Long> {
    Optional<CategoriaEntity> findByNome(String nome);
}
