package br.com.chamadoti.infrastructure.persistence.entity;

import br.com.chamadoti.domain.chamado.Prioridade;
import br.com.chamadoti.domain.chamado.StatusChamado;
import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "chamado")
public class ChamadoEntity {
    @Id public Long id;
    @Column(nullable = false, unique = true, length = 40) public String protocolo;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "solicitante_id") public UsuarioEntity solicitante;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "tecnico_id") public UsuarioEntity tecnico;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "categoria_id") public CategoriaEntity categoria;
    @Column(name = "artigo_solucao_id") public Long artigoSolucaoId;
    @Column(nullable = false, length = 30) public String tipo;
    @Column(nullable = false, length = 160) public String titulo;
    @Column(nullable = false, columnDefinition = "text") public String descricao;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 25) public StatusChamado status;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 10) public Prioridade prioridade;
    @Column(nullable = false, length = 10) public String impacto;
    @Column(nullable = false, length = 10) public String urgencia;
    @Column(name = "aberto_em", nullable = false) public LocalDateTime abertoEm;
    @Column(name = "primeira_resposta_em") public LocalDateTime primeiraRespostaEm;
    @Column(name = "limite_primeira_resposta", nullable = false) public LocalDateTime limitePrimeiraResposta;
    @Column(name = "limite_resolucao", nullable = false) public LocalDateTime limiteResolucao;
    @Column(name = "resolvido_em") public LocalDateTime resolvidoEm;
    @Column(name = "fechado_em") public LocalDateTime fechadoEm;
    @Column(name = "cancelado_em") public LocalDateTime canceladoEm;
    @Column(columnDefinition = "text") public String solucao;
    @Version public Long versao;
}
