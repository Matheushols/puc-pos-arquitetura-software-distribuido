import { criarAplicacao } from './aplicacao.js';
import { buscarProdutoNoCatalogo } from './catalogo.js';
import { lerConfiguracao } from './configuracao.js';
import { criarClienteStripe } from './stripe.js';

const configuracao = lerConfiguracao();
const stripe = criarClienteStripe(configuracao.chaveSecretaStripe);

if (!stripe) console.warn('STRIPE_SECRET_KEY ausente: o checkout responderá 503 até ser configurado.');
if (!configuracao.segredoWebhookStripe) console.warn('STRIPE_WEBHOOK_SECRET ausente: o webhook responderá 503.');

criarAplicacao({
  stripe,
  segredoWebhook: configuracao.segredoWebhookStripe,
  enderecoApp: configuracao.enderecoApp,
  buscarProduto: buscarProdutoNoCatalogo,
}).listen(configuracao.porta, () => {
  console.info(`Serviço do Bazar em http://localhost:${configuracao.porta}`);
});
