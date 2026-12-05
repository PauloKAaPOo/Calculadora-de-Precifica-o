package br.com.calculadora.precificacao.dto;

import java.math.BigDecimal;
import java.util.List;

/**
 * Tudo o que a API devolve depois do cálculo.
 * Cada campo corresponde a um "resultado esperado" do desafio.
 */
public record ResultadoPrecificacao(
        String nomeProduto,

        /* Preço de venda sugerido */
        BigDecimal precoVenda,

        /* Valor em R$ e % de cada componente do preço */
        List<ComponentePreco> componentes,

        /* Lucro estimado por unidade */
        BigDecimal lucroUnitario,
        BigDecimal lucroPercentual,

        /* Margem de contribuição estimada */
        BigDecimal margemContribuicao,
        BigDecimal margemContribuicaoPercentual,

        /* Diferença margem × markup (pedida no "Atenção" do desafio) */
        BigDecimal markupMultiplicador,
        BigDecimal precoComAcrescimoSobreCusto,
        BigDecimal margemRealComAcrescimoSobreCusto,

        /* "Demonstra como chegou ao resultado" */
        List<String> memoriaCalculo
) {
}