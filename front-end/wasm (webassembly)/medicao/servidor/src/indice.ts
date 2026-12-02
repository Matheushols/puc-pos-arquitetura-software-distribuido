import { criarAplicacao } from './aplicacao.ts';

const PORTA = Number(process.env.PORTA ?? 3002);

criarAplicacao().listen(PORTA, () => {
  console.warn(`Servidor de medição em http://localhost:${PORTA} (não faz parte do produto)`);
});
