package br.com.chamadoti.infrastructure.persistence.entity;
import jakarta.persistence.*;
import java.time.LocalDateTime;
@Entity @Table(name="artigo")
public class ArtigoEntity {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) public Long id;
    @Column(name="categoria_id",nullable=false) public Long categoriaId;
    @Column(name="autor_id",nullable=false) public Long autorId;
    @Column(nullable=false,length=200) public String titulo;
    @Column(nullable=false,columnDefinition="text") public String conteudo;
    @Column(nullable=false) public boolean publicado;
    @Column(name="atualizado_em",nullable=false) public LocalDateTime atualizadoEm;
    @Version public Long versao;
}
