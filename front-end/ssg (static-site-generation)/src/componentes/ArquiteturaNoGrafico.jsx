import { ARQUITETURA_ATUAL, POSICOES_POR_ARQUITETURA, calcularPonto } from "../utils/eixos";
import * as estilos from "./ArquiteturaNoGrafico.module.css";

const RAIO_DO_PONTO = 11;
const AFASTAMENTO_DO_ROTULO = 20;
const ALTURA_DA_LINHA_DO_ROTULO = 22;

function posicionarRotulo(ponto) {
  if (ponto.rotuloAcima) {
    const topo = ponto.y - AFASTAMENTO_DO_ROTULO - ALTURA_DA_LINHA_DO_ROTULO;
    return { x: ponto.x, y: topo, alinhamento: "middle" };
  }

  return { x: ponto.x + AFASTAMENTO_DO_ROTULO, y: ponto.y, alinhamento: "start" };
}

const PontoArquitetura = ({ ponto, arquitetura, stack, estaAtual }) => {
  const rotulo = posicionarRotulo(ponto);

  return (
    <g>
      <circle className={estaAtual ? estilos.pontoAtual : estilos.ponto} cx={ponto.x} cy={ponto.y} r={RAIO_DO_PONTO} />
      <text className={estilos.rotuloDoPonto} x={rotulo.x} y={rotulo.y} textAnchor={rotulo.alinhamento}>
        {arquitetura}
      </text>
      <text className={estilos.stackDoPonto} x={rotulo.x} y={rotulo.y + ALTURA_DA_LINHA_DO_ROTULO} textAnchor={rotulo.alinhamento}>
        {stack}
      </text>
    </g>
  );
};

const LigacaoEntrePontos = ({ pontos }) => {
  const [origem, destino] = pontos;
  return <line className={estilos.ligacao} x1={origem.x} y1={origem.y} x2={destino.x} y2={destino.y} />;
};

const ArquiteturaNoGrafico = ({ orientacao, ancora, arquitetura, stack, ordem }) => {
  const pontos = POSICOES_POR_ARQUITETURA[ancora].map((posicao) => calcularPonto(orientacao, posicao));
  const temDoisMomentos = pontos.length > 1;
  const estaAtual = ancora === ARQUITETURA_ATUAL;

  return (
    <a
      href={`#${ancora}`}
      className={`${estilos.arquitetura} ${estilos[orientacao]}`}
      style={{ "--ordem": ordem }}
      aria-label={`${arquitetura} com ${stack}: ir para o projeto`}
    >
      {temDoisMomentos && <LigacaoEntrePontos pontos={pontos} />}
      {pontos.map((ponto) => (
        <PontoArquitetura key={`${ponto.x}-${ponto.y}`} ponto={ponto} arquitetura={arquitetura} stack={stack} estaAtual={estaAtual} />
      ))}
    </a>
  );
};

export default ArquiteturaNoGrafico;
