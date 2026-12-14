package br.com.chamadoti.infrastructure.persistence.entity;
import jakarta.persistence.*;
@Entity @Table(name="regra_sla")
public class RegraSlaEntity {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) public Long id;
    @Column(name="categoria_id",nullable=false) public Long categoriaId;
    @Column(nullable=false,length=10) public String prioridade;
    @Column(name="primeira_resposta_minutos",nullable=false) public int primeiraRespostaMinutos;
    @Column(name="resolucao_minutos",nullable=false) public int resolucaoMinutos;
    @Version public Long versao;
}
