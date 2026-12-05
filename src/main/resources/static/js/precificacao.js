// ===== Calculadora de precificação (front-end) =====
// O front-end só coleta os dados, valida o básico e mostra o resultado.
// TODA a conta é feita no back-end Java (PrecificacaoService).

const form = document.getElementById('form-preco');
const listaDespesas = document.getElementById('lista-despesas');
const caixaErros = document.getElementById('caixa-erros');
const btnCalcular = document.getElementById('btn-calcular');

let ultimoPedido = null;     // dados enviados no último cálculo
let ultimoResultado = null;  // resposta da API no último cálculo
const cenarios = [];         // cenários salvos (ficam só na memória do navegador)

// ---------------------------------------------------------------------------
// Despesas variáveis: cada uma é uma linha criada dinamicamente
// ---------------------------------------------------------------------------
function adicionarDespesa(nome = '', tipo = 'VALOR', valor = '') {
    const linha = document.createElement('div');
    linha.className = 'linha-despesa';
    linha.innerHTML = `
        <input type="text" class="desp-nome" placeholder="Ex.: Comissão" aria-label="Nome da despesa" maxlength="60">
        <select class="desp-tipo" aria-label="Tipo da despesa">
            <option value="VALOR">R$</option>
            <option value="PERCENTUAL">%</option>
        </select>
        <input type="number" class="desp-valor" min="0" step="0.01" placeholder="0,00" aria-label="Valor da despesa">
        <button type="button" class="btn-remover" title="Remover" aria-label="Remover despesa">×</button>`;

    // Os valores entram por .value (e não no HTML) para que nada digitado vire código
    linha.querySelector('.desp-nome').value = nome;
    linha.querySelector('.desp-tipo').value = tipo;
    linha.querySelector('.desp-valor').value = valor;
    linha.querySelector('.btn-remover').addEventListener('click', () => linha.remove());

    listaDespesas.appendChild(linha);
}

// ---------------------------------------------------------------------------
// Despesas fixas: mostra só os campos do modo escolhido
// ---------------------------------------------------------------------------
function modoSelecionado() {
    return document.querySelector('input[name="modoDespesaFixa"]:checked').value;
}

function atualizarCamposFixos() {
    const modo = modoSelecionado();
    document.getElementById('campos-rateio').classList.toggle('oculto', modo !== 'RATEIO');
    document.getElementById('campos-percentual').classList.toggle('oculto', modo !== 'PERCENTUAL');
}

// ---------------------------------------------------------------------------
// Ler e validar o formulário
// ---------------------------------------------------------------------------
function numero(id) {
    const texto = document.getElementById(id).value.trim();
    return texto === '' ? null : Number(texto);
}

function lerFormulario() {
    const erros = [];

    const despesasVariaveis = [...listaDespesas.querySelectorAll('.linha-despesa')]
        // linhas totalmente vazias são ignoradas
        .filter(linha => linha.querySelector('.desp-nome').value.trim() !== ''
            || linha.querySelector('.desp-valor').value.trim() !== '')
        .map((linha, i) => {
            const nome = linha.querySelector('.desp-nome').value.trim();
            const tipo = linha.querySelector('.desp-tipo').value;
            const texto = linha.querySelector('.desp-valor').value.trim();
            const valor = texto === '' ? null : Number(texto);

            if (!nome) erros.push(`Despesa ${i + 1}: informe o nome.`);
            if (valor === null || valor < 0) erros.push(`Despesa ${i + 1}: informe um valor maior ou igual a zero.`);
            if (tipo === 'PERCENTUAL' && valor >= 100) erros.push(`Despesa ${i + 1}: o percentual deve ser menor que 100.`);
            return { nome, tipo, valor };
        });

    const dados = {
        nomeProduto: document.getElementById('nomeProduto').value.trim(),
        custoDireto: numero('custoDireto'),
        despesasVariaveis,
        impostosPercentual: numero('impostosPercentual'),
        modoDespesaFixa: modoSelecionado(),
        despesasFixasMensais: numero('despesasFixasMensais'),
        quantidadeVendasMes: numero('quantidadeVendasMes'),
        despesasFixasPercentual: numero('despesasFixasPercentual'),
        margemLucroPercentual: numero('margemLucroPercentual')
    };

    if (!dados.nomeProduto) erros.push('Informe o nome do produto ou serviço.');
    if (!(dados.custoDireto > 0)) erros.push('O custo direto deve ser maior que zero.');
    if (dados.impostosPercentual === null || dados.impostosPercentual < 0 || dados.impostosPercentual >= 100) {
        erros.push('Impostos: informe um percentual entre 0 e 99,99 (use 0 se não houver).');
    }
    if (dados.margemLucroPercentual === null || dados.margemLucroPercentual < 0 || dados.margemLucroPercentual >= 100) {
        erros.push('Margem: informe um percentual entre 0 e 99,99.');
    }
    if (dados.modoDespesaFixa === 'RATEIO') {
        if (!(dados.despesasFixasMensais > 0)) erros.push('Informe o total de despesas fixas do mês.');
        if (!Number.isInteger(dados.quantidadeVendasMes) || dados.quantidadeVendasMes < 1) {
            erros.push('Informe as vendas do mês (número inteiro, pelo menos 1).');
        }
    }
    if (dados.modoDespesaFixa === 'PERCENTUAL') {
        const p = dados.despesasFixasPercentual;
        if (p === null || p < 0 || p >= 100) erros.push('Informe as despesas fixas em % do faturamento (entre 0 e 99,99).');
    }

    return { dados, erros };
}

// ---------------------------------------------------------------------------
// Calcular: envia os dados para a API Java
// ---------------------------------------------------------------------------
async function calcular() {
    const { dados, erros } = lerFormulario();
    if (erros.length > 0) {
        mostrarErros(caixaErros, 'Corrija os campos abaixo:', erros);
        return;
    }

    btnCalcular.disabled = true;
    try {
        const resultado = await postJson('/api/precificacao/calcular', dados);
        mostrarErros(caixaErros, null);
        ultimoPedido = dados;
        ultimoResultado = resultado;
        mostrarResultado(resultado, dados);
    } catch (e) {
        mostrarErros(caixaErros, e.message, e.detalhes || []);
    } finally {
        btnCalcular.disabled = false;
    }
}

// ---------------------------------------------------------------------------
// Mostrar o resultado na tela
// ---------------------------------------------------------------------------
function mostrarResultado(r, pedido) {
    document.getElementById('vazio').classList.add('oculto');
    document.getElementById('resultado').classList.remove('oculto');

    document.getElementById('res-nome').textContent = r.nomeProduto;
    document.getElementById('res-preco').textContent = moeda(r.precoVenda);
    document.getElementById('res-lucro').textContent = moeda(r.lucroUnitario);
    document.getElementById('res-lucro-pct').textContent = `${pct(r.lucroPercentual)} do preço`;
    document.getElementById('res-mc').textContent = moeda(r.margemContribuicao);
    document.getElementById('res-mc-pct').textContent = `${pct(r.margemContribuicaoPercentual)} do preço`;
    document.getElementById('res-markup').textContent =
        '× ' + Number(r.markupMultiplicador).toLocaleString('pt-BR', { maximumFractionDigits: 4 });

    // Barra colorida: a largura de cada fatia é o % daquele componente no preço
    document.getElementById('barra').innerHTML = r.componentes
        .filter(c => Number(c.percentualDoPreco) > 0)
        .map(c => `<div class="cat-${c.categoria}" style="width:${Number(c.percentualDoPreco)}%"
                        title="${escaparHtml(c.nome)}: ${pct(c.percentualDoPreco)}"></div>`)
        .join('');

    // Tabela com R$ e % de cada componente
    document.getElementById('tabela-componentes').innerHTML = r.componentes.map(c => `
        <tr>
            <td><span class="bolinha cat-${c.categoria}"></span>${escaparHtml(c.nome)}</td>
            <td class="num">${moeda(c.valor)}</td>
            <td class="num">${pct(c.percentualDoPreco)}</td>
        </tr>`).join('') + `
        <tr>
            <td><strong>Preço de venda</strong></td>
            <td class="num"><strong>${moeda(r.precoVenda)}</strong></td>
            <td class="num"><strong>100%</strong></td>
        </tr>`;

    document.getElementById('texto-markup').innerHTML =
        `Com <strong>${pct(pedido.margemLucroPercentual)} de margem sobre o preço</strong>, o custo direto foi ` +
        `multiplicado por <strong>${Number(r.markupMultiplicador).toLocaleString('pt-BR')}</strong>. ` +
        `Se você apenas somasse ${pct(pedido.margemLucroPercentual)} aos custos (markup), o preço seria ` +
        `<strong>${moeda(r.precoComAcrescimoSobreCusto)}</strong> e a margem real cairia para ` +
        `<strong>${pct(r.margemRealComAcrescimoSobreCusto)}</strong>.`;

    document.getElementById('memoria').innerHTML =
        r.memoriaCalculo.map(linha => `<li>${escaparHtml(linha)}</li>`).join('');
}

// ---------------------------------------------------------------------------
// Cenários: guarda resultados para comparar lado a lado
// ---------------------------------------------------------------------------
function salvarCenario() {
    if (!ultimoResultado) return;
    cenarios.push({
        rotulo: `${cenarios.length + 1}. ${ultimoResultado.nomeProduto}`,
        custo: ultimoPedido.custoDireto,
        margem: ultimoPedido.margemLucroPercentual,
        preco: ultimoResultado.precoVenda,
        lucro: ultimoResultado.lucroUnitario,
        mcPct: ultimoResultado.margemContribuicaoPercentual
    });
    mostrarCenarios();
}

function mostrarCenarios() {
    document.getElementById('secao-cenarios').classList.toggle('oculto', cenarios.length === 0);
    document.getElementById('tabela-cenarios').innerHTML = cenarios.map((c, i) => `
        <tr>
            <td>${escaparHtml(c.rotulo)}</td>
            <td class="num">${moeda(c.custo)}</td>
            <td class="num">${pct(c.margem)}</td>
            <td class="num"><strong>${moeda(c.preco)}</strong></td>
            <td class="num">${moeda(c.lucro)}</td>
            <td class="num">${pct(c.mcPct)}</td>
            <td><button type="button" class="btn-remover" data-indice="${i}" aria-label="Remover cenário">×</button></td>
        </tr>`).join('');
}

// ---------------------------------------------------------------------------
// Exemplos prontos e limpeza do formulário
// ---------------------------------------------------------------------------
function preencher(campos, despesas) {
    limpar();
    listaDespesas.innerHTML = '';
    for (const [id, valor] of Object.entries(campos)) {
        if (id === 'modoDespesaFixa') {
            document.querySelector(`input[name="modoDespesaFixa"][value="${valor}"]`).checked = true;
        } else {
            document.getElementById(id).value = valor;
        }
    }
    despesas.forEach(d => adicionarDespesa(d.nome, d.tipo, d.valor));
    atualizarCamposFixos();
    calcular();
}

// Exemplo do enunciado: custo R$ 50, despesas variáveis R$ 8, impostos 12%
function exemploEnunciado() {
    preencher(
        { nomeProduto: 'Produto exemplo', custoDireto: 50, impostosPercentual: 12,
            modoDespesaFixa: 'NENHUMA', margemLucroPercentual: 20 },
        [{ nome: 'Despesas variáveis', tipo: 'VALOR', valor: 8 }]
    );
}

// Exemplo completo: despesas em R$ e em %, com rateio das despesas fixas
function exemploCompleto() {
    preencher(
        { nomeProduto: 'Camiseta personalizada', custoDireto: 32.5, impostosPercentual: 6,
            modoDespesaFixa: 'RATEIO', despesasFixasMensais: 4500, quantidadeVendasMes: 600,
            margemLucroPercentual: 15 },
        [
            { nome: 'Comissão do vendedor', tipo: 'PERCENTUAL', valor: 5 },
            { nome: 'Taxa do cartão', tipo: 'PERCENTUAL', valor: 3.5 },
            { nome: 'Embalagem', tipo: 'VALOR', valor: 2.2 }
        ]
    );
}

function limpar() {
    form.reset();
    listaDespesas.innerHTML = '';
    adicionarDespesa();
    atualizarCamposFixos();
    mostrarErros(caixaErros, null);
    ultimoResultado = null;
    document.getElementById('resultado').classList.add('oculto');
    document.getElementById('vazio').classList.remove('oculto');
}

// ---------------------------------------------------------------------------
// Eventos (ligam os botões às funções)
// ---------------------------------------------------------------------------
form.addEventListener('submit', (evento) => {
    evento.preventDefault();   // impede o recarregamento da página
    calcular();
});
form.addEventListener('change', (e) => {
    if (e.target.name === 'modoDespesaFixa') atualizarCamposFixos();
});

document.getElementById('btn-add-despesa').addEventListener('click', () => adicionarDespesa());
document.getElementById('btn-exemplo').addEventListener('click', exemploEnunciado);
document.getElementById('btn-exemplo-completo').addEventListener('click', exemploCompleto);
document.getElementById('btn-limpar').addEventListener('click', limpar);
document.getElementById('btn-salvar-cenario').addEventListener('click', salvarCenario);

// Um único "ouvinte" para todos os botões × da tabela de cenários (delegação de eventos)
document.getElementById('tabela-cenarios').addEventListener('click', (e) => {
    const botao = e.target.closest('button[data-indice]');
    if (!botao) return;
    cenarios.splice(Number(botao.dataset.indice), 1);
    mostrarCenarios();
});

// Estado inicial: uma linha de despesa vazia
adicionarDespesa();
atualizarCamposFixos();