package br.com.calculadora.comum;

import java.util.List;

/**
 * Formato padrão de erro devolvido pela API, por exemplo:
 * { "mensagem": "Verifique os campos informados.", "detalhes": ["Informe o custo direto."] }
 */
public record ErroResposta(String mensagem, List<String> detalhes) {

    public static ErroResposta de(String mensagem) {
        return new ErroResposta(mensagem, List.of());
    }
}