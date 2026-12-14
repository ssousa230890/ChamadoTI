package br.com.chamadoti.infrastructure.persistence.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "categoria")
public class CategoriaEntity {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    @Column(nullable = false, unique = true, length = 120) public String nome;
    @Column(nullable = false, length = 500) public String descricao;
    @Column(nullable = false) public boolean ativa;
    @Version public Long versao;
}
