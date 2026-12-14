package br.com.chamadoti.infrastructure.persistence.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "usuario")
public class UsuarioEntity {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;
    @Column(nullable = false, length = 160) public String nome;
    @Column(nullable = false, unique = true, length = 254) public String email;
    @Column(name = "senha_hash", nullable = false, length = 100) public String senhaHash;
    @Column(nullable = false, length = 20) public String perfil;
    @Column(length = 160) public String especialidade;
    @Column(length = 100000) public String foto;
    @Column(nullable = false) public boolean ativo;
    @Column(name = "versao_autenticacao", nullable = false) public long versaoAutenticacao;
    @Column(name = "criado_em", nullable = false) public LocalDateTime criadoEm;
    @Version public Long versao;

    public String getNome() { return nome; }
    public Long getId() { return id; }
    public String getEmail() { return email; }
    public String getEspecialidade() { return especialidade; }
}
