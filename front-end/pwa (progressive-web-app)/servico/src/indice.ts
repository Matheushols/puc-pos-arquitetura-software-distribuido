import { criarAplicacao } from './aplicacao.js';
import { lerConfiguracao } from './configuracao.js';

const configuracao = lerConfiguracao();

criarAplicacao().listen(configuracao.porta, () => {
  console.info(`Serviço do Bazar em http://localhost:${configuracao.porta}`);
});
