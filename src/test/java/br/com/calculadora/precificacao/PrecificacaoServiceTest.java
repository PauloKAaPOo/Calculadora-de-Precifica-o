package br.com.calculadora.precificacao;

import br.com.calculadora.comum.RegraDeNegocioException;
import br.com.calculadora.precificacao.dto.ComponentePreco;
import br.com.calculadora.precificacao.dto.DespesaVariavel;
import br.com.calculadora.precificacao.dto.PrecificacaoRequest;
import br.com.calculadora.precificacao.dto.PrecificacaoRequest.ModoDespesaFixa;
import br.com.calculadora.precificacao.dto.ResultadoPrecificacao;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Prova que a fórmula está correta. Rode com: mvn test
 */
class PrecificacaoServiceTest {

    private final PrecificacaoService service = new PrecificacaoService();

    private static BigDecimal bd(String valor) {
        return new BigDecimal(valor);
    }

    @Test
    void exemploDoEnunciado() {
        // custo R$ 50 + despesas R$ 8, impostos 12%, margem 20%
        var req = new PrecificacaoRequest("Produto exemplo", bd("50"),
                List.of(new DespesaVariavel("Despesas variáveis", DespesaVariavel.Tipo.VALOR, bd("8"))),
                bd("12"), ModoDespesaFixa.NENHUMA, null, null, null, bd("20"));

        ResultadoPrecificacao r = service.calcular(req);

        // 58 ÷ (1 − 0,32) = 58 ÷ 0,68 = 85,29
        assertThat(r.precoVenda()).isEqualByComparingTo("85.29");
        // 85,29 − 50 − 8 − 10,23 (impostos) = 17,06
        assertThat(r.lucroUnitario()).isEqualByComparingTo("17.06");
        assertThat(r.lucroPercentual()).isEqualByComparingTo("20.00");
    }

    @Test
    void somaDosComponentesIgualAoPreco() {
        var req = new PrecificacaoRequest("Serviço", bd("120"),
                List.of(new DespesaVariavel("Comissão", DespesaVariavel.Tipo.PERCENTUAL, bd("5")),
                        new DespesaVariavel("Taxa do cartão", DespesaVariavel.Tipo.PERCENTUAL, bd("3.5")),
                        new DespesaVariavel("Embalagem", DespesaVariavel.Tipo.VALOR, bd("4.30"))),
                bd("8"), ModoDespesaFixa.RATEIO, bd("3000"), 450, null, bd("15"));

        ResultadoPrecificacao r = service.calcular(req);

        BigDecimal soma = r.componentes().stream()
                .map(ComponentePreco::valor)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        assertThat(soma).isEqualByComparingTo(r.precoVenda());
    }

    @Test
    void markupDeMesmoPercentualGeraMargemMenor() {
        var req = new PrecificacaoRequest("Produto", bd("50"),
                List.of(new DespesaVariavel("Frete", DespesaVariavel.Tipo.VALOR, bd("8"))),
                bd("12"), ModoDespesaFixa.NENHUMA, null, null, null, bd("20"));

        ResultadoPrecificacao r = service.calcular(req);

        // 58 × 1,20 = 69,60 → depois dos impostos, a margem real fica bem abaixo de 20%
        assertThat(r.precoComAcrescimoSobreCusto()).isEqualByComparingTo("69.60");
        assertThat(r.margemRealComAcrescimoSobreCusto()).isLessThan(bd("20"));
    }

    @Test
    void percentuaisSomando100OuMaisSaoRejeitados() {
        var req = new PrecificacaoRequest("Impossível", bd("10"), List.of(),
                bd("40"), ModoDespesaFixa.PERCENTUAL, null, null, bd("30"), bd("30"));

        assertThatThrownBy(() -> service.calcular(req))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessageContaining("menor que 100%");
    }

    @Test
    void rateioSemQuantidadeDeVendasEhRejeitado() {
        var req = new PrecificacaoRequest("Sem quantidade", bd("10"), List.of(),
                bd("10"), ModoDespesaFixa.RATEIO, bd("1000"), null, null, bd("10"));

        assertThatThrownBy(() -> service.calcular(req))
                .isInstanceOf(RegraDeNegocioException.class);
    }
}