import { criarAplicacao } from "./aplicacao.js";

const porta = Number(process.env.PORTA ?? 4202);

criarAplicacao().listen(porta, () => {
  console.info(`sismos-servico ouvindo na porta ${porta}`);
});
