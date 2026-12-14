package br.com.chamadoti.infrastructure.persistence.specification;

import br.com.chamadoti.application.dto.ItsmDto;
import br.com.chamadoti.infrastructure.persistence.entity.ChamadoEntity;
import org.springframework.data.jpa.domain.Specification;
import java.util.Locale;

public final class ChamadoSpecifications {
    private ChamadoSpecifications() {}
    public static Specification<ChamadoEntity> filtrar(ItsmDto.Filtro f,Long solicitanteId) {
        return (r,q,b)->{
            var p=new java.util.ArrayList<jakarta.persistence.criteria.Predicate>();
            if(solicitanteId!=null)p.add(b.equal(r.get("solicitante").get("id"),solicitanteId));
            if(f.status()!=null)p.add(b.equal(r.get("status"),f.status()));
            if(f.prioridade()!=null)p.add(b.equal(r.get("prioridade"),f.prioridade()));
            if(f.categoriaId()!=null)p.add(b.equal(r.get("categoria").get("id"),f.categoriaId()));
            if(f.tecnicoId()!=null)p.add(b.equal(r.get("tecnico").get("id"),f.tecnicoId()));
            if(f.protocolo()!=null&&!f.protocolo().isBlank())p.add(b.like(b.lower(r.get("protocolo")),like(f.protocolo()),'\\'));
            if(f.texto()!=null&&!f.texto().isBlank())p.add(b.or(b.like(b.lower(r.get("titulo")),like(f.texto()),'\\'),b.like(b.lower(r.get("descricao")),like(f.texto()),'\\'),b.like(b.lower(r.get("protocolo")),like(f.texto()),'\\'),b.like(b.lower(r.get("solicitante").get("nome")),like(f.texto()),'\\')));
            return b.and(p.toArray(jakarta.persistence.criteria.Predicate[]::new));
        };
    }
    public static String like(String texto) { return "%"+texto.strip().toLowerCase(Locale.ROOT).replace("\\","\\\\").replace("%","\\%").replace("_","\\_")+"%"; }
}
