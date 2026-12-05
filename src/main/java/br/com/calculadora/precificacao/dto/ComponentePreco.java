package br.com.calculadora.precificacao.dto;

import java.math.BigDecimal;

/**
 * Uma "fatia" do preço de venda: quanto em R$ e quanto em % do preço.
 * A categoria é usada pelo front-end para colorir:
 * CUSTO, DESPESA_VARIAVEL, IMPOSTO, DESPESA_FIXA ou LUCRO.
 */
public record ComponentePreco(
        String nome,
        String categoria,
        BigDecimal valor,
        BigDecimal percentualDoPreco
) {
}