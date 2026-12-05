package br.com.calculadora.precificacao.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

/**
 * Uma despesa que acontece A CADA VENDA.
 * Pode ser um valor em reais (frete R$ 8,00) ou um percentual
 * sobre o preço de venda (comissão 5%, taxa do cartão 3%).
 */
public record DespesaVariavel(

        @NotBlank(message = "Informe o nome de cada despesa variável.")
        String nome,

        @NotNull(message = "Informe se a despesa variável é em R$ ou em %.")
        Tipo tipo,

        @NotNull(message = "Informe o valor de cada despesa variável.")
        @DecimalMin(value = "0.0", message = "Despesas variáveis não podem ser negativas.")
        BigDecimal valor
) {
    public enum Tipo {
        VALOR,      // valor em reais por unidade vendida
        PERCENTUAL  // percentual sobre o preço de venda
    }
}