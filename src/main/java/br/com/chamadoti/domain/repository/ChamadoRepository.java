package br.com.chamadoti.domain.repository;

import java.io.IOException;
import java.util.List;
import java.util.Optional;
import br.com.chamadoti.domain.chamado.Chamado;

public interface ChamadoRepository {
    void salvar(Chamado chamado) throws IOException;
    Optional<Chamado> buscarPorId(long id);
    List<Chamado> listar();
    long proximoId();
}
