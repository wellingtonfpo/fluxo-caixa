package br.edu.ads.fluxocaixa.exception;

import java.util.Comparator;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import br.edu.ads.fluxocaixa.dto.ErroResponse;
import br.edu.ads.fluxocaixa.dto.ErroResponse.ErroCampo;

/** Traduz exceções para o formato de erro do contrato da API. */
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(DadosInvalidosException.class)
    ResponseEntity<ErroResponse> dadosInvalidos(DadosInvalidosException ex) {
        return resposta(HttpStatus.BAD_REQUEST, "VALIDACAO", "Dados inválidos.", ex.getErros());
    }

    @ExceptionHandler(RequisicaoInvalidaException.class)
    ResponseEntity<ErroResponse> requisicaoInvalida(RequisicaoInvalidaException ex) {
        return resposta(HttpStatus.BAD_REQUEST, "REQUISICAO_INVALIDA", ex.getMessage(), List.of());
    }

    @ExceptionHandler(LancamentoNaoEncontradoException.class)
    ResponseEntity<ErroResponse> naoEncontrado(LancamentoNaoEncontradoException ex) {
        return resposta(HttpStatus.NOT_FOUND, "NAO_ENCONTRADO", ex.getMessage(), List.of());
    }

    @ExceptionHandler(SaldoInsuficienteException.class)
    ResponseEntity<ErroResponse> saldoInsuficiente(SaldoInsuficienteException ex) {
        return resposta(HttpStatus.UNPROCESSABLE_ENTITY, "SALDO_INSUFICIENTE", ex.getMessage(), List.of());
    }

    @ExceptionHandler(LancamentoFechadoException.class)
    ResponseEntity<ErroResponse> lancamentoFechado(LancamentoFechadoException ex) {
        return resposta(HttpStatus.UNPROCESSABLE_ENTITY, "LANCAMENTO_FECHADO", ex.getMessage(), List.of());
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<ErroResponse> inesperado(Exception ex) {
        log.error("Erro inesperado", ex);
        return resposta(HttpStatus.INTERNAL_SERVER_ERROR, "ERRO_INTERNO",
                "Erro interno. Tente novamente mais tarde.", List.of());
    }

    /** Bean Validation do corpo da requisição. */
    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException ex,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        List<ErroCampo> erros = ex.getBindingResult().getFieldErrors().stream()
                .map(e -> new ErroCampo(e.getField(), e.getDefaultMessage()))
                .sorted(Comparator.comparing(ErroCampo::campo).thenComparing(ErroCampo::mensagem))
                .toList();
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(new ErroResponse(400, "VALIDACAO", "Dados inválidos.", erros));
    }

    /** Demais erros do Spring MVC (JSON malformado, enum inválido, rota inexistente, método não permitido...). */
    @Override
    protected ResponseEntity<Object> handleExceptionInternal(Exception ex, Object body, HttpHeaders headers,
            HttpStatusCode statusCode, WebRequest request) {
        int status = statusCode.value();
        ErroResponse erro = switch (status) {
            case 400 -> ErroResponse.de(status, "REQUISICAO_INVALIDA", "Requisição inválida.");
            case 404 -> ErroResponse.de(status, "NAO_ENCONTRADO", "Recurso não encontrado.");
            case 405 -> ErroResponse.de(status, "METODO_NAO_PERMITIDO", "Método não permitido.");
            case 415 -> ErroResponse.de(status, "MIDIA_NAO_SUPORTADA", "Tipo de conteúdo não suportado.");
            default -> ErroResponse.de(status, "ERRO_INTERNO", "Erro interno. Tente novamente mais tarde.");
        };
        return ResponseEntity.status(statusCode).headers(headers).body(erro);
    }

    private ResponseEntity<ErroResponse> resposta(HttpStatus status, String codigo, String mensagem,
            List<ErroCampo> erros) {
        return ResponseEntity.status(status)
                .body(new ErroResponse(status.value(), codigo, mensagem, erros));
    }
}
