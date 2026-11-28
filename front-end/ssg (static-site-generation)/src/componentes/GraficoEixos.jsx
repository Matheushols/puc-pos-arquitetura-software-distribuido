import {
  ARQUITETURA_ATUAL,
  COLUNAS_ONDE,
  DIMENSOES,
  LINHAS_QUANDO,
  POSICAO_CHEGADA_DO_VISITANTE,
  POSICOES_POR_ARQUITETURA,
  calcularPonto,
  calcularX,
  calcularY,
} from "../utils/eixos";
import * as estilos from "./GraficoEixos.module.css";

const RAIO_DO_PONTO = 11;
const AFASTAMENTO_DO_ROTULO = 20;
const AFASTAMENTO_DO_EIXO = 28;
const ALTURA_DA_LINHA_DO_ROTULO = 22;

const Eixos = () => {
  const inicioX = calcularX(0);
  const inicioY = calcularY(0);

  return (
    <g>
      <line className={estilos.eixo} x1={inicioX} y1={inicioY} x2={calcularX(1)} y2={inicioY} pathLength="1" />
      <line className={estilos.eixo} x1={inicioX} y1={inicioY} x2={inicioX} y2={calcularY(1)} pathLength="1" />
      <text className={estilos.tituloDoEixo} x={inicioX - AFASTAMENTO_DO_EIXO} y={inicioY - AFASTAMENTO_DO_EIXO} textAnchor="end">
        quando ↓ · onde →
      </text>
      {COLUNAS_ONDE.map(({ chave, rotulo, posicao }) => (
        <text key={chave} className={estilos.rotuloDoEixo} x={calcularX(posicao)} y={inicioY - AFASTAMENTO_DO_EIXO} textAnchor="middle">
          {rotulo}
        </text>
      ))}
      {LINHAS_QUANDO.map(({ chave, rotulo, posicao }) => (
        <text key={chave} className={estilos.rotuloDoEixo} x={inicioX - AFASTAMENTO_DO_EIXO} y={calcularY(posicao)} textAnchor="end" dominantBaseline="middle">
          {rotulo}
        </text>
      ))}
    </g>
  );
};

const ChegadaDoVisitante = () => {
  const y = calcularY(POSICAO_CHEGADA_DO_VISITANTE);

  return (
    <g>
      <line className={estilos.chegada} x1={calcularX(0)} y1={y} x2={calcularX(1)} y2={y} />
      <text className={estilos.rotuloDaChegada} x={calcularX(1)} y={y - 10} textAnchor="end">
        o visitante chega aqui
      </text>
    </g>
  );
};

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

const Arquitetura = ({ ancora, arquitetura, stack, ordem }) => {
  const pontos = POSICOES_POR_ARQUITETURA[ancora].map(calcularPonto);
  const temDoisMomentos = pontos.length > 1;
  const estaAtual = ancora === ARQUITETURA_ATUAL;

  return (
    <a href={`#${ancora}`} className={estilos.arquitetura} style={{ "--ordem": ordem }} aria-label={`${arquitetura} com ${stack}`}>
      {temDoisMomentos && <LigacaoEntrePontos pontos={pontos} />}
      {pontos.map((ponto) => (
        <PontoArquitetura key={`${ponto.x}-${ponto.y}`} ponto={ponto} arquitetura={arquitetura} stack={stack} estaAtual={estaAtual} />
      ))}
    </a>
  );
};

const GraficoEixos = ({ arquiteturas }) => (
  <svg className={estilos.grafico} viewBox={`0 0 ${DIMENSOES.largura} ${DIMENSOES.altura}`}>
    <Eixos />
    <ChegadaDoVisitante />
    {arquiteturas.map((arquitetura) => (
      <Arquitetura key={arquitetura.ancora} {...arquitetura} />
    ))}
  </svg>
);

export default GraficoEixos;
