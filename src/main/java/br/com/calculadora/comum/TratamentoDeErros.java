package br.com.calculadora.comum;

import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.List;

/**
 * Captura exceções de TODOS os controllers e devolve um JSON amigável (HTTP 400).
 */
@RestControllerAdvice
public class TratamentoDeErros {

    /** Falhas das anotações de validação (@NotNull, @DecimalMin...) nos DTOs. */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErroResposta> validacao(MethodArgumentNotValidException ex) {
        List<String> detalhes = ex.getBindingResult().getFieldErrors().stream()
                .map(erro -> erro.getDefaultMessage())
                .distinct()
                .toList();
        return ResponseEntity.badRequest()
                .body(new ErroResposta("Verifique os campos informados.", detalhes));
    }

    /** Regras de negócio violadas (lançadas pelo Service). */
    @ExceptionHandler(RegraDeNegocioException.class)
    public ResponseEntity<ErroResposta> regraDeNegocio(RegraDeNegocioException ex) {
        return ResponseEntity.badRequest().body(ErroResposta.de(ex.getMessage()));
    }

    /** JSON mal formado ou com tipo errado (ex.: texto onde deveria ser número). */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ErroResposta> jsonInvalido(HttpMessageNotReadableException ex) {
        return ResponseEntity.badRequest()
                .body(ErroResposta.de("Dados em formato inválido. Confira se os números estão corretos."));
    }
}