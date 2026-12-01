// Client-side A/B test, written only to be measured against the edge Worker.
// It mirrors what script-based tools do: ask a flag service, then patch the DOM.

const TEXTO_TESTE = 'Testar 14 dias grátis'

function aplicarDestaque(variante) {
  document.querySelector('.planos')?.setAttribute('data-variante', variante)
}

function aplicarTextoBotao(variante) {
  if (variante !== 'testar') return
  for (const botao of document.querySelectorAll('a.botao[href*="essencial"], a.botao[href*="time"]')) {
    botao.textContent = TEXTO_TESTE
  }
}

function aplicarBanner(variante) {
  if (variante !== 'ligado') return
  const faixa = document.createElement('aside')
  faixa.className = 'faixa-promocao'
  faixa.setAttribute('aria-label', 'Promoção')
  faixa.innerHTML = '<strong>Até 31 de dezembro:</strong> três meses com 30% de desconto no plano Time.'
  document.querySelector('.pular').after(faixa)
}

const resposta = await fetch('/comparacao/flags.json', { cache: 'no-store' })
const variantes = await resposta.json()

aplicarDestaque(variantes['destaque-plano'])
aplicarTextoBotao(variantes['cta-texto'])
aplicarBanner(variantes['banner-promocao'])
performance.mark('farol:variante-final')
