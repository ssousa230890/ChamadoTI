package br.com.chamadoti.infrastructure.persistence.entity;
import jakarta.persistence.*;
import java.time.LocalDateTime;
@Entity @Table(name="historico")
public class HistoricoEntity {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) public Long id;
    @Column(name="chamado_id",nullable=false) public Long chamadoId;
    @ManyToOne(fetch=FetchType.LAZY,optional=false) @JoinColumn(name="autor_id") public UsuarioEntity autor;
    @Column(name="tipo_evento",nullable=false,length=40) public String tipoEvento;
    @Column(nullable=false,length=10) public String visibilidade;
    @Column(nullable=false,columnDefinition="text") public String conteudo;
    @Column(name="valor_anterior",columnDefinition="text") public String valorAnterior;
    @Column(name="valor_novo",columnDefinition="text") public String valorNovo;
    @Column(name="criado_em",nullable=false) public LocalDateTime criadoEm;
}
