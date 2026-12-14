package br.com.chamadoti.infrastructure.persistence.mapper;

import br.com.chamadoti.domain.chamado.*;
import br.com.chamadoti.infrastructure.persistence.entity.ChamadoEntity;

public final class ChamadoMapper {
    private ChamadoMapper() {}

    public static Chamado dominio(ChamadoEntity entity) {
        return new Chamado(entity.id, entity.titulo, entity.descricao,
                new Solicitante(entity.solicitante.getNome(), entity.solicitante.getEmail()),
                entity.prioridade, entity.status,
                entity.tecnico == null ? null : new Tecnico(entity.tecnico.getNome(),
                        entity.tecnico.getEspecialidade() == null ? "Suporte" : entity.tecnico.getEspecialidade(), entity.tecnico.getId()),
                entity.abertoEm, entity.solucao);
    }
}
