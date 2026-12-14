package br.com.chamadoti.interfaces.web;

import br.com.chamadoti.domain.exception.*;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolationException;
import java.io.IOException;
import java.net.URI;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.*;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.server.ResponseStatusException;

@RestControllerAdvice
public class TratamentoErros {
    @ExceptionHandler(RegraNegocioException.class)
    ResponseEntity<ProblemDetail> negocio(RegraNegocioException e, HttpServletRequest r) { return erro(422,e.getMessage(),r); }
    @ExceptionHandler(RecursoNaoEncontradoException.class)
    ResponseEntity<ProblemDetail> naoEncontrado(RecursoNaoEncontradoException e,HttpServletRequest r) { return erro(404,e.getMessage(),r); }
    @ExceptionHandler(AuthenticationException.class)
    ResponseEntity<ProblemDetail> autenticar(AuthenticationException e,HttpServletRequest r) { return erro(401,"Credenciais inválidas ou autenticação necessária.",r); }
    @ExceptionHandler(AccessDeniedException.class)
    ResponseEntity<ProblemDetail> permissao(AccessDeniedException e,HttpServletRequest r) { return erro(403,"Você não tem permissão para esta operação.",r); }
    @ExceptionHandler({HttpMessageNotReadableException.class,MethodArgumentTypeMismatchException.class,ConstraintViolationException.class})
    ResponseEntity<ProblemDetail> entrada(Exception e,HttpServletRequest r) { return erro(400,"Dados inválidos. Confira os campos e tente novamente.",r); }
    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<ProblemDetail> validacao(MethodArgumentNotValidException e,HttpServletRequest r) {
        return erro(400,"Campos inválidos: " + String.join(", ", e.getBindingResult().getFieldErrors().stream().map(x->x.getField()).distinct().toList()),r);
    }
    @ExceptionHandler({DataIntegrityViolationException.class,ObjectOptimisticLockingFailureException.class})
    ResponseEntity<ProblemDetail> conflito(Exception e,HttpServletRequest r) { return erro(409,"Conflito de dados. Atualize a página e confira valores duplicados ou referências.",r); }
    @ExceptionHandler(ResponseStatusException.class)
    ResponseEntity<ProblemDetail> status(ResponseStatusException e,HttpServletRequest r) { return erro(e.getStatusCode().value(),e.getReason()==null?"Operação indisponível.":e.getReason(),r); }
    @ExceptionHandler({org.springframework.web.servlet.resource.NoResourceFoundException.class,
            org.springframework.web.HttpRequestMethodNotSupportedException.class,
            org.springframework.web.HttpMediaTypeNotSupportedException.class,
            org.springframework.web.HttpMediaTypeNotAcceptableException.class,
            org.springframework.web.method.annotation.HandlerMethodValidationException.class,
            org.springframework.web.bind.MissingServletRequestParameterException.class})
    ResponseEntity<ProblemDetail> protocolo(Exception e,HttpServletRequest r) {
        return erro(((org.springframework.web.ErrorResponse)e).getStatusCode().value(),"Recurso ou formato da requisição indisponível.",r);
    }
    @ExceptionHandler({IOException.class,Exception.class})
    ResponseEntity<ProblemDetail> inesperado(Exception e,HttpServletRequest r) {
        var referencia=java.util.UUID.randomUUID().toString();
        // Persistência pode incluir SQL e valores na mensagem: registre somente tipo e correlação.
        LoggerFactory.getLogger(getClass()).error("Falha interna ref={} tipo={}",referencia,e.getClass().getSimpleName());
        return erro(500,"Não foi possível concluir a operação. Tente novamente.",r);
    }
    private ResponseEntity<ProblemDetail> erro(int status,String detalhe,HttpServletRequest r) {
        var p=ProblemDetail.forStatusAndDetail(HttpStatus.valueOf(status),detalhe);p.setInstance(URI.create(r.getRequestURI()));
        var resposta=ResponseEntity.status(status).contentType(MediaType.APPLICATION_PROBLEM_JSON).cacheControl(CacheControl.noStore());
        if(status==401)resposta.header(HttpHeaders.WWW_AUTHENTICATE,"Bearer");
        return resposta.body(p);
    }
}
