// ===== Funções usadas pelas 3 ferramentas =====

const formatoMoeda = new Intl.NumberFormat('pt-BR', { style: 'currency', currency: 'BRL' });

/** 85.29 → "R$ 85,29" */
function moeda(valor) {
    return formatoMoeda.format(Number(valor));
}

/** 12.5 → "12,5%" */
function pct(valor) {
    return Number(valor).toLocaleString('pt-BR', { maximumFractionDigits: 2 }) + '%';
}

/**
 * Evita que um texto digitado pelo usuário vire HTML (proteção contra XSS).
 * Ex.: "<script>" vira "&lt;script&gt;" e aparece como texto.
 */
function escaparHtml(texto) {
    return String(texto)
        .replaceAll('&', '&amp;')
        .replaceAll('<', '&lt;')
        .replaceAll('>', '&gt;')
        .replaceAll('"', '&quot;')
        .replaceAll("'", '&#39;');
}

/**
 * Envia JSON para a API (POST) e devolve a resposta já convertida.
 * Se a API responder erro (400, 500...), lança um Error com a mensagem do back-end.
 */
async function postJson(url, dados) {
    let resposta;
    try {
        resposta = await fetch(url, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify(dados)
        });
    } catch (e) {
        throw new Error('Não foi possível falar com o servidor. Ele pode estar iniciando — tente de novo em alguns segundos.');
    }

    const corpo = await resposta.json().catch(() => null);
    if (!resposta.ok) {
        const erro = new Error(corpo?.mensagem || `Erro ${resposta.status} no servidor.`);
        erro.detalhes = corpo?.detalhes || [];
        throw erro;
    }
    return corpo;
}

/** Mostra uma lista de erros dentro de um elemento (ou esconde se não houver mensagem). */
function mostrarErros(elemento, mensagem, detalhes = []) {
    if (!mensagem) {
        elemento.classList.add('oculto');
        elemento.innerHTML = '';
        return;
    }
    const itens = detalhes.map(d => `<li>${escaparHtml(d)}</li>`).join('');
    elemento.innerHTML = `<strong>${escaparHtml(mensagem)}</strong>${itens ? `<ul>${itens}</ul>` : ''}`;
    elemento.classList.remove('oculto');
}