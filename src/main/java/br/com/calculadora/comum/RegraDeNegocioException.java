package br.com.calculadora.comum;

/**
 * Erro "esperado": o usuário mandou dados que não fazem sentido para a regra
 * de negócio (ex.: percentuais que somam 100% ou mais).
 * O TratadorDeErros transforma esta exceção em resposta HTTP 400.
 */
public class RegraDeNegocioException extends RuntimeException {

    public RegraDeNegocioException(String mensagem) {
        super(mensagem);
    }
}