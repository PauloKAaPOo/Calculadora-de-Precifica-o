package br.com.calculadora.precificacao.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.List;

/**
 * Dados que o usuário preenche no formulário.
 * As anotações fazem a validação básica ANTES de chegar no Service.
 */
public record PrecificacaoRequest(

        @NotBlank(message = "Informe o nome do produto ou serviço.")
        @Size(max = 120, message = "O nome pode ter no máximo 120 caracteres.")
        String nomeProduto,

        @NotNull(message = "Informe o custo direto.")
        @DecimalMin(value = "0.01", message = "O custo direto deve ser maior que zero.")
        BigDecimal custoDireto,

        @Valid // manda validar também cada DespesaVariavel da lista
        List<DespesaVariavel> despesasVariaveis,

        @NotNull(message = "Informe o percentual de impostos (use 0 se não houver).")
        @DecimalMin(value = "0.0", message = "Impostos não podem ser negativos.")
        @DecimalMax(value = "100.0", inclusive = false, message = "Impostos devem ser menores que 100%.")
        BigDecimal impostosPercentual,

        @NotNull(message = "Escolha como considerar as despesas fixas.")
        ModoDespesaFixa modoDespesaFixa,

        /* Usados quando modoDespesaFixa = RATEIO */
        BigDecimal despesasFixasMensais,
        Integer quantidadeVendasMes,

        /* Usado quando modoDespesaFixa = PERCENTUAL */
        BigDecimal despesasFixasPercentual,

        @NotNull(message = "Informe a margem de lucro desejada.")
        @DecimalMin(value = "0.0", message = "A margem de lucro não pode ser negativa.")
        @DecimalMax(value = "100.0", inclusive = false, message = "A margem deve ser menor que 100%.")
        BigDecimal margemLucroPercentual
) {
    /** As 3 formas de considerar despesas fixas ("quando aplicável", como pede o desafio). */
    public enum ModoDespesaFixa {
        NENHUMA,    // não considerar despesas fixas
        RATEIO,     // despesas fixas do mês ÷ vendas no mês = R$ por unidade
        PERCENTUAL  // despesas fixas como % do faturamento
    }
}