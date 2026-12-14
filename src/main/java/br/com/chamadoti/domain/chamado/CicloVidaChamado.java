package br.com.chamadoti.domain.chamado;

import br.com.chamadoti.domain.exception.RegraNegocioException;
import java.util.Set;

public final class CicloVidaChamado {
    private CicloVidaChamado() {}
    public static void validar(StatusChamado origem,StatusChamado destino,boolean temTecnico,String solucao) {
        if(origem==null||destino==null)throw new RegraNegocioException("Estados de origem e destino são obrigatórios.");
        Set<StatusChamado> permitidos=switch(origem) {
            case ABERTO -> Set.of(StatusChamado.EM_TRIAGEM,StatusChamado.CANCELADO);
            case EM_TRIAGEM -> Set.of(StatusChamado.EM_ATENDIMENTO,StatusChamado.CANCELADO);
            case EM_ATENDIMENTO -> Set.of(StatusChamado.AGUARDANDO_USUARIO,StatusChamado.RESOLVIDO,StatusChamado.CANCELADO);
            case AGUARDANDO_USUARIO -> Set.of(StatusChamado.EM_ATENDIMENTO,StatusChamado.CANCELADO);
            case RESOLVIDO -> Set.of(StatusChamado.FECHADO);
            case FECHADO,CANCELADO -> Set.of();
        };
        if(!permitidos.contains(destino))throw new RegraNegocioException("Transição não permitida: %s → %s.".formatted(origem,destino));
        if(Set.of(StatusChamado.EM_ATENDIMENTO,StatusChamado.AGUARDANDO_USUARIO,StatusChamado.RESOLVIDO,StatusChamado.FECHADO).contains(destino)&&!temTecnico)
            throw new RegraNegocioException("A transição exige técnico responsável.");
        if(Set.of(StatusChamado.RESOLVIDO,StatusChamado.FECHADO).contains(destino)&&(solucao==null||solucao.isBlank()))
            throw new RegraNegocioException("Informe a solução para resolver ou fechar o chamado.");
    }
    public static Prioridade prioridade(Impacto impacto,Urgencia urgencia) {
        int pontos=impacto.ordinal()+urgencia.ordinal();
        return switch(pontos){case 0->Prioridade.BAIXA;case 1,2->Prioridade.MEDIA;case 3->Prioridade.ALTA;default->Prioridade.CRITICA;};
    }
    public static boolean encerrado(StatusChamado status) { return Set.of(StatusChamado.RESOLVIDO,StatusChamado.FECHADO,StatusChamado.CANCELADO).contains(status); }
}
