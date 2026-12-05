package br.com.calculadora.precificacao;

import br.com.calculadora.comum.RegraDeNegocioException;
import br.com.calculadora.precificacao.dto.ComponentePreco;
import br.com.calculadora.precificacao.dto.DespesaVariavel;
import br.com.calculadora.precificacao.dto.PrecificacaoRequest;
import br.com.calculadora.precificacao.dto.PrecificacaoRequest.ModoDespesaFixa;
import br.com.calculadora.precificacao.dto.ResultadoPrecificacao;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Regra de negócio da calculadora de precificação (sem IA: cálculo determinístico).
 *
 * FÓRMULA (margem sobre o preço de venda):
 *
 *                     custos em R$ por unidade
 *   Preço = ------------------------------------------------
 *            1 - (impostos% + despesas% + fixas% + margem%)
 *
 * Por que dividir? Impostos, comissões e a margem são percentuais DO PREÇO,
 * que ainda não conhecemos. Se o preço é P:
 *   P = custos + P × (soma dos %)   →   P × (1 - soma dos %) = custos
 */
@Service
public class PrecificacaoService {

    private static final BigDecimal CEM = new BigDecimal("100");
    private static final int ESCALA_INTERNA = 10;   // casas decimais nas contas intermediárias
    private static final RoundingMode ARREDONDAMENTO = RoundingMode.HALF_UP;
    private static final Locale BRASIL = Locale.of("pt", "BR");

    public ResultadoPrecificacao calcular(PrecificacaoRequest req) {
        List<DespesaVariavel> despesas = req.despesasVariaveis() == null ? List.of() : req.despesasVariaveis();
        BigDecimal custo = req.custoDireto();
        BigDecimal impostosPerc = req.impostosPercentual();
        BigDecimal margemPerc = req.margemLucroPercentual();

        // ===== 1) Separar o que é R$ do que é % =====
        BigDecimal despVarReais = somarDespesas(despesas, DespesaVariavel.Tipo.VALOR);
        BigDecimal despVarPerc = somarDespesas(despesas, DespesaVariavel.Tipo.PERCENTUAL);

        BigDecimal fixaPorUnidade = BigDecimal.ZERO;   // usado no modo RATEIO
        BigDecimal fixaPerc = BigDecimal.ZERO;         // usado no modo PERCENTUAL
        switch (req.modoDespesaFixa()) {
            case RATEIO -> fixaPorUnidade = calcularRateio(req);
            case PERCENTUAL -> fixaPerc = validarPercentualFixo(req);
            case NENHUMA -> { /* nada a fazer */ }
        }

        BigDecimal somaReais = custo.add(despVarReais).add(fixaPorUnidade);
        BigDecimal somaPerc = impostosPerc.add(despVarPerc).add(fixaPerc).add(margemPerc);

        if (somaPerc.compareTo(CEM) >= 0) {
            throw new RegraDeNegocioException(
                    "A soma dos percentuais (impostos + despesas em % + despesas fixas em % + margem) é "
                            + porcento(somaPerc) + ". Ela precisa ser menor que 100%, senão não existe "
                            + "preço que cubra tudo. Reduza a margem ou as despesas percentuais.");
        }

        // ===== 2) Aplicar a fórmula =====
        BigDecimal fracao = somaPerc.divide(CEM, ESCALA_INTERNA, ARREDONDAMENTO);   // ex.: 32% → 0,32
        BigDecimal divisor = BigDecimal.ONE.subtract(fracao);                       // ex.: 1 - 0,32 = 0,68
        BigDecimal preco = somaReais.divide(divisor, 2, ARREDONDAMENTO);            // ex.: 58 ÷ 0,68 = 85,29

        // ===== 3) Decompor o preço em componentes (R$ e %) =====
        List<ComponentePreco> componentes = new ArrayList<>();

        BigDecimal custoReais = dinheiro(custo);
        componentes.add(componente("Custo direto", "CUSTO", custoReais, preco));

        BigDecimal despVarTotal = BigDecimal.ZERO;
        for (DespesaVariavel d : despesas) {
            boolean percentual = d.tipo() == DespesaVariavel.Tipo.PERCENTUAL;
            BigDecimal valor = percentual ? percentualDe(preco, d.valor()) : dinheiro(d.valor());
            String nome = percentual ? d.nome().trim() + " (" + porcento(d.valor()) + ")" : d.nome().trim();
            componentes.add(componente(nome, "DESPESA_VARIAVEL", valor, preco));
            despVarTotal = despVarTotal.add(valor);
        }

        BigDecimal impostosReais = percentualDe(preco, impostosPerc);
        componentes.add(componente("Impostos (" + porcento(impostosPerc) + ")", "IMPOSTO", impostosReais, preco));

        BigDecimal fixaReais = BigDecimal.ZERO;
        if (req.modoDespesaFixa() == ModoDespesaFixa.RATEIO) {
            fixaReais = dinheiro(fixaPorUnidade);
            componentes.add(componente("Despesas fixas (rateio)", "DESPESA_FIXA", fixaReais, preco));
        } else if (req.modoDespesaFixa() == ModoDespesaFixa.PERCENTUAL) {
            fixaReais = percentualDe(preco, fixaPerc);
            componentes.add(componente("Despesas fixas (" + porcento(fixaPerc) + ")", "DESPESA_FIXA", fixaReais, preco));
        }

        // O lucro é "o que sobra": assim a soma dos componentes bate exatamente com o preço.
        BigDecimal lucro = preco.subtract(custoReais).subtract(despVarTotal).subtract(impostosReais).subtract(fixaReais);
        componentes.add(componente("Lucro", "LUCRO", lucro, preco));

        // ===== 4) Indicadores =====
        // Margem de contribuição = preço - custos e despesas VARIÁVEIS (o que cada venda
        // "contribui" para pagar as despesas fixas e gerar lucro).
        BigDecimal margemContribuicao = preco.subtract(custoReais).subtract(despVarTotal).subtract(impostosReais);

        // Markup equivalente: por quanto o custo direto foi multiplicado.
        BigDecimal markup = preco.divide(custo, 4, ARREDONDAMENTO);

        // Comparação margem × markup: e se somássemos a "margem" como acréscimo sobre os custos?
        BigDecimal precoAcrescimo = somaReais
                .multiply(BigDecimal.ONE.add(margemPerc.divide(CEM, ESCALA_INTERNA, ARREDONDAMENTO)))
                .setScale(2, ARREDONDAMENTO);
        BigDecimal percSemMargem = impostosPerc.add(despVarPerc).add(fixaPerc);
        BigDecimal lucroAcrescimo = precoAcrescimo
                .subtract(somaReais)
                .subtract(precoAcrescimo.multiply(percSemMargem).divide(CEM, ESCALA_INTERNA, ARREDONDAMENTO));
        BigDecimal margemRealAcrescimo = percentualSobre(lucroAcrescimo, precoAcrescimo);

        // ===== 5) Memória de cálculo ("como chegou ao resultado") =====
        List<String> memoria = new ArrayList<>();
        memoria.add("Custos em R$ por unidade: custo direto " + reais(custo)
                + " + despesas variáveis em R$ " + reais(despVarReais)
                + " + despesas fixas rateadas " + reais(fixaPorUnidade)
                + " = " + reais(somaReais) + ".");
        memoria.add("Percentuais sobre o preço: impostos " + porcento(impostosPerc)
                + " + despesas variáveis em % " + porcento(despVarPerc)
                + " + despesas fixas em % " + porcento(fixaPerc)
                + " + margem " + porcento(margemPerc)
                + " = " + porcento(somaPerc) + ".");
        memoria.add("Preço = " + reais(somaReais) + " ÷ (1 − " + numero(fracao) + ") = "
                + reais(somaReais) + " ÷ " + numero(divisor) + " = " + reais(preco) + ".");
        if (req.modoDespesaFixa() == ModoDespesaFixa.RATEIO) {
            memoria.add("Rateio das despesas fixas: " + reais(req.despesasFixasMensais()) + " ÷ "
                    + req.quantidadeVendasMes() + " vendas no mês = " + reais(fixaPorUnidade) + " por unidade.");
        }
        memoria.add("Conferência: " + reais(preco) + " − custo " + reais(custoReais)
                + " − despesas variáveis " + reais(despVarTotal)
                + " − impostos " + reais(impostosReais)
                + " − despesas fixas " + reais(fixaReais)
                + " = lucro de " + reais(lucro) + " (" + porcento(percentualSobre(lucro, preco)) + " do preço).");

        return new ResultadoPrecificacao(
                req.nomeProduto().trim(),
                preco,
                componentes,
                lucro,
                percentualSobre(lucro, preco),
                margemContribuicao,
                percentualSobre(margemContribuicao, preco),
                markup,
                precoAcrescimo,
                margemRealAcrescimo,
                memoria
        );
    }

    // ======================== métodos auxiliares ========================

    private BigDecimal somarDespesas(List<DespesaVariavel> despesas, DespesaVariavel.Tipo tipo) {
        return despesas.stream()
                .filter(d -> d.tipo() == tipo)
                .map(DespesaVariavel::valor)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private BigDecimal calcularRateio(PrecificacaoRequest req) {
        if (req.despesasFixasMensais() == null || req.despesasFixasMensais().signum() <= 0) {
            throw new RegraDeNegocioException("No rateio, informe o total de despesas fixas do mês (maior que zero).");
        }
        if (req.quantidadeVendasMes() == null || req.quantidadeVendasMes() < 1) {
            throw new RegraDeNegocioException("No rateio, informe quantas unidades espera vender no mês (pelo menos 1).");
        }
        return req.despesasFixasMensais()
                .divide(BigDecimal.valueOf(req.quantidadeVendasMes()), ESCALA_INTERNA, ARREDONDAMENTO);
    }

    private BigDecimal validarPercentualFixo(PrecificacaoRequest req) {
        BigDecimal p = req.despesasFixasPercentual();
        if (p == null || p.signum() < 0 || p.compareTo(CEM) >= 0) {
            throw new RegraDeNegocioException("Informe as despesas fixas como % do faturamento (entre 0 e 100).");
        }
        return p;
    }

    /** Base × percentual ÷ 100, arredondado em centavos. Ex.: 12% de 85,29 = 10,23 */
    private BigDecimal percentualDe(BigDecimal base, BigDecimal percentual) {
        return base.multiply(percentual).divide(CEM, 2, ARREDONDAMENTO);
    }

    /** parte ÷ todo × 100, com 2 casas. Ex.: 17,06 de 85,29 = 20% */
    private BigDecimal percentualSobre(BigDecimal parte, BigDecimal todo) {
        if (todo.signum() == 0) return BigDecimal.ZERO;
        return parte.multiply(CEM).divide(todo, 2, ARREDONDAMENTO);
    }

    private BigDecimal dinheiro(BigDecimal valor) {
        return valor.setScale(2, ARREDONDAMENTO);
    }

    private ComponentePreco componente(String nome, String categoria, BigDecimal valor, BigDecimal preco) {
        return new ComponentePreco(nome, categoria, valor, percentualSobre(valor, preco));
    }

    // ---- formatação brasileira (R$ 1.234,56 e 12,5%) para a memória de cálculo ----
    private String reais(BigDecimal valor) {
        return NumberFormat.getCurrencyInstance(BRASIL).format(valor);
    }

    private String porcento(BigDecimal valor) {
        return new DecimalFormat("#,##0.##", DecimalFormatSymbols.getInstance(BRASIL)).format(valor) + "%";
    }

    private String numero(BigDecimal valor) {
        return new DecimalFormat("#,##0.####", DecimalFormatSymbols.getInstance(BRASIL)).format(valor);
    }
}