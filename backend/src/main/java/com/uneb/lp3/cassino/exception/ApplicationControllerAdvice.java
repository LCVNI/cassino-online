package com.uneb.lp3.cassino.exception;

import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Path;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.ErrorResponse;
import org.springframework.web.ErrorResponseException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

@RestControllerAdvice
public class ApplicationControllerAdvice {
    private static final Logger LOG = LoggerFactory.getLogger(ApplicationControllerAdvice.class);

    @ExceptionHandler(RegistroNaoEncontradoException.class)
    public ResponseEntity<ErroResposta> tratarRegistroNaoEncontrado(RegistroNaoEncontradoException ex) {
        ErroResposta erro = new ErroResposta(HttpStatus.NOT_FOUND.value(), ex.getMessage(), List.of());
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(erro);
    }

    @ExceptionHandler(RegraNegocioException.class)
    public ResponseEntity<ErroResposta> tratarRegraNegocio(RegraNegocioException ex) {
        ErroResposta erro = new ErroResposta(HttpStatus.CONFLICT.value(), ex.getMessage(), List.of());
        return ResponseEntity.status(HttpStatus.CONFLICT).body(erro);
    }

    @ExceptionHandler(DadoInvalidoException.class)
    public ResponseEntity<ErroResposta> tratarDadoInvalido(DadoInvalidoException ex) {
        ErroResposta erro = new ErroResposta(HttpStatus.BAD_REQUEST.value(), ex.getMessage(), List.of());
        return ResponseEntity.badRequest().body(erro);
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ErroResposta> tratarIntegridadeDados(DataIntegrityViolationException ex) {
        LOG.warn("Violação de integridade dos dados", ex);
        ErroResposta erro = new ErroResposta(
                HttpStatus.CONFLICT.value(),
                "Conflito de integridade nos dados: registro duplicado ou com dependências vinculadas",
                List.of()
        );
        return ResponseEntity.status(HttpStatus.CONFLICT).body(erro);
    }

    @ExceptionHandler(ObjectOptimisticLockingFailureException.class)
    public ResponseEntity<ErroResposta> tratarConflitoConcorrencia(ObjectOptimisticLockingFailureException ex) {
        ErroResposta erro = new ErroResposta(
                HttpStatus.CONFLICT.value(),
                "Conflito de concorrência ao atualizar o registro. Tente novamente.",
                List.of()
        );
        return ResponseEntity.status(HttpStatus.CONFLICT).body(erro);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErroResposta> tratarValidacaoCorpo(MethodArgumentNotValidException ex) {
        List<CampoErro> campos = ex.getBindingResult().getFieldErrors().stream()
                .map(error -> new CampoErro(error.getField(), error.getDefaultMessage()))
                .toList();
        List<CampoErro> errosGlobais = ex.getBindingResult().getGlobalErrors().stream()
                .map(error -> new CampoErro(error.getObjectName(), error.getDefaultMessage()))
                .toList();
        List<CampoErro> todosCampos = java.util.stream.Stream.concat(campos.stream(), errosGlobais.stream()).toList();
        ErroResposta erro = new ErroResposta(
                HttpStatus.BAD_REQUEST.value(),
                "Erro de validação nos dados enviados",
                todosCampos
        );
        return ResponseEntity.badRequest().body(erro);
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ErroResposta> tratarValidacaoParametros(ConstraintViolationException ex) {
        List<CampoErro> campos = ex.getConstraintViolations().stream()
                .map(violation -> new CampoErro(extrairNomeCampo(violation.getPropertyPath()), violation.getMessage()))
                .toList();
        ErroResposta erro = new ErroResposta(
                HttpStatus.BAD_REQUEST.value(),
                "Erro de validação nos parâmetros da requisição",
                campos
        );
        return ResponseEntity.badRequest().body(erro);
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ErroResposta> tratarTipoInvalido(MethodArgumentTypeMismatchException ex) {
        String nome = ex.getName();
        Object valor = ex.getValue();
        String mensagem = "Parâmetro '" + nome + "' inválido: o valor '" + valor + "' não é do tipo esperado";
        ErroResposta erro = new ErroResposta(HttpStatus.BAD_REQUEST.value(), mensagem, List.of());
        return ResponseEntity.badRequest().body(erro);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ErroResposta> tratarCorpoMalformado(HttpMessageNotReadableException ex) {
        String causa = ex.getMostSpecificCause() != null
                ? ex.getMostSpecificCause().getMessage()
                : ex.getMessage();
        LOG.warn("Corpo JSON inválido ou malformado: {}", causa);
        ErroResposta erro = new ErroResposta(
                HttpStatus.BAD_REQUEST.value(),
                "Corpo da requisição inválido ou malformado",
                List.of()
        );
        return ResponseEntity.badRequest().body(erro);
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ErroResposta> tratarAcessoNegado(AccessDeniedException ex) {
        ErroResposta erro = new ErroResposta(
                HttpStatus.FORBIDDEN.value(),
                "Acesso negado",
                List.of()
        );
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(erro);
    }

    @ExceptionHandler({
            ErrorResponseException.class,
            NoResourceFoundException.class,
            HttpRequestMethodNotSupportedException.class
    })
    public ResponseEntity<ErroResposta> tratarErroSpringMvc(Exception ex) {
        if (ex instanceof ErrorResponse errorResponse) {
            return responderErrorResponse(errorResponse);
        }
        return responderErroInterno(ex);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErroResposta> tratarErroInesperado(Exception ex) {
        if (ex instanceof ErrorResponse errorResponse) {
            return responderErrorResponse(errorResponse);
        }
        return responderErroInterno(ex);
    }

    private ResponseEntity<ErroResposta> responderErrorResponse(ErrorResponse errorResponse) {
        int status = errorResponse.getStatusCode().value();
        String mensagem = switch (status) {
            case 400 -> "Requisição inválida";
            case 404 -> "Recurso não encontrado";
            case 405 -> "Método HTTP não suportado para este recurso";
            default -> "Erro ao processar a requisição";
        };
        return ResponseEntity.status(status).body(new ErroResposta(status, mensagem, List.of()));
    }

    private ResponseEntity<ErroResposta> responderErroInterno(Exception ex) {
        LOG.error("Erro interno inesperado na API", ex);
        ErroResposta erro = new ErroResposta(
                HttpStatus.INTERNAL_SERVER_ERROR.value(),
                "Erro interno inesperado no servidor",
                List.of()
        );
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(erro);
    }

    private String extrairNomeCampo(Path propertyPath) {
        String ultimo = "";
        for (Path.Node node : propertyPath) {
            if (node.getName() != null) {
                ultimo = node.getName();
            }
        }
        return ultimo;
    }
}
