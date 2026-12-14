package br.com.chamadoti.infrastructure.persistence.repository;

import br.com.chamadoti.infrastructure.persistence.entity.UsuarioEntity;
import java.util.Optional;
import java.util.List;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UsuarioJpaRepository extends JpaRepository<UsuarioEntity, Long> {
    Optional<UsuarioEntity> findByEmail(String email);
    @org.springframework.data.jpa.repository.Query("""
            select u.id as id, u.email as email, u.perfil as perfil,
                   u.ativo as ativo, u.versaoAutenticacao as versaoAutenticacao
            from UsuarioEntity u where u.email = :email
            """)
    Optional<UsuarioAutenticacaoView> buscarAutenticacaoPorEmail(@org.springframework.data.repository.query.Param("email") String email);
    boolean existsByPerfilAndAtivoTrue(String perfil);
    List<UsuarioEntity> findByAtivoTrueAndPerfilIn(List<String> perfis);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    List<UsuarioEntity> findByPerfilOrderById(String perfil);
}
