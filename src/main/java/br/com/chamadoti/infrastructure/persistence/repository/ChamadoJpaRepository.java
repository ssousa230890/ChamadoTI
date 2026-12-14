package br.com.chamadoti.infrastructure.persistence.repository;

import br.com.chamadoti.infrastructure.persistence.entity.ChamadoEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface ChamadoJpaRepository extends JpaRepository<ChamadoEntity, Long>, JpaSpecificationExecutor<ChamadoEntity> {
    @Override
    @org.springframework.data.jpa.repository.EntityGraph(attributePaths={"solicitante","tecnico","categoria"})
    org.springframework.data.domain.Page<ChamadoEntity> findAll(org.springframework.data.jpa.domain.Specification<ChamadoEntity> filtro,
            org.springframework.data.domain.Pageable pagina);
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("select c from ChamadoEntity c where c.id = :id")
    java.util.Optional<ChamadoEntity> buscarParaAtualizar(@org.springframework.data.repository.query.Param("id") long id);
}
