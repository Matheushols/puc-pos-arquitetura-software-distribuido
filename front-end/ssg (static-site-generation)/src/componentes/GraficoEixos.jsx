import {
  ARQUITETURA_ATUAL,
  ORIENTACOES,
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
const AFASTAMENTO_DO_TEXTO_DA_CHEGADA = 10;
const Y_DO_TITULO_DOS_EIXOS = 20;

const Eixos = ({ orientacao }) => {
  const { horizontal, vertical } = ORIENTACOES[orientacao];
  const inicioX = calcularX(orientacao, 0);
  const inicioY = calcularY(orientacao, 0);
  const yDosRotulos = inicioY - AFASTAMENTO_DO_EIXO;
  const xDosRotulos = inicioX - AFASTAMENTO_DO_EIXO;

  return (
    <g>
      <line className={estilos.eixo} x1={inicioX} y1={inicioY} x2={calcularX(orientacao, 1)} y2={inicioY} pathLength="1" />
      <line className={estilos.eixo} x1={inicioX} y1={inicioY} x2={inicioX} y2={calcularY(orientacao, 1)} pathLength="1" />
      <text className={estilos.tituloDoEixo} x={0} y={Y_DO_TITULO_DOS_EIXOS}>
        {vertical.nome} ↓ · {horizontal.nome} →
      </text>
      {horizontal.faixas.map(({ chave, rotulo }) => (
        <text key={chave} className={estilos.rotuloDoEixo} x={calcularX(orientacao, horizontal.posicoes[chave])} y={yDosRotulos} textAnchor="middle">
          {rotulo}
        </text>
      ))}
      {vertical.faixas.map(({ chave, rotulo }) => (
        <text key={chave} className={estilos.rotuloDoEixo} x={xDosRotulos} y={calcularY(orientacao, vertical.posicoes[chave])} textAnchor="end" dominantBaseline="middle">
          {rotulo}
        </text>
      ))}
    </g>
  );
};

const ChegadaDoVisitante = ({ orientacao }) => {
  const fracao = ORIENTACOES[orientacao].chegadaDoVisitante;
  const quandoEstaNaVertical = ORIENTACOES[orientacao].vertical.nome === "quando";

  if (quandoEstaNaVertical) {
    const y = calcularY(orientacao, fracao);
    const fimX = calcularX(orientacao, 1);

    return (
      <g>
        <line className={estilos.chegada} x1={calcularX(orientacao, 0)} y1={y} x2={fimX} y2={y} />
        <text className={estilos.rotuloDaChegada} x={fimX} y={y - AFASTAMENTO_DO_TEXTO_DA_CHEGADA} textAnchor="end">
          o visitante chega aqui
        </text>
      </g>
    );
  }

  const x = calcularX(orientacao, fracao);
  const fimY = calcularY(orientacao, 1);
  const xDoTexto = x - AFASTAMENTO_DO_TEXTO_DA_CHEGADA;

  return (
    <g>
      <line className={estilos.chegada} x1={x} y1={calcularY(orientacao, 0)} x2={x} y2={fimY} />
      <text className={estilos.rotuloDaChegada} x={xDoTexto} y={fimY} transform={`rotate(-90 ${xDoTexto} ${fimY})`}>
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

const Arquitetura = ({ orientacao, ancora, arquitetura, stack, ordem }) => {
  const pontos = POSICOES_POR_ARQUITETURA[ancora].map((posicao) => calcularPonto(orientacao, posicao));
  const temDoisMomentos = pontos.length > 1;
  const estaAtual = ancora === ARQUITETURA_ATUAL;

  return (
    <a href={`#${ancora}`} className={estilos.arquitetura} style={{ "--ordem": ordem }} aria-label={`${arquitetura} com ${stack}: ir para o projeto`}>
      {temDoisMomentos && <LigacaoEntrePontos pontos={pontos} />}
      {pontos.map((ponto) => (
        <PontoArquitetura key={`${ponto.x}-${ponto.y}`} ponto={ponto} arquitetura={arquitetura} stack={stack} estaAtual={estaAtual} />
      ))}
    </a>
  );
};

const DESCRICAO_DO_GRAFICO =
  "Plano com duas dimensões: onde o HTML é produzido, no servidor ou no cliente, e quando, no build, na requisição ou durante a navegação. " +
  "SSG, com Gatsby, é a única produzida no build, antes de o visitante chegar. MPA, com PHP, é produzida no servidor a cada requisição. " +
  "SSR, com Next.js, ocupa dois pontos ligados: servidor na requisição e cliente na navegação. SPA, com React, é produzida no cliente durante a navegação. " +
  "A mesma informação está na tabela comparativa.";

// role="img" would hide the point links from assistive technology, so the chart is a
// named group: title and description summarise it, and each point stays a real link.
const Plano = ({ orientacao, arquiteturas }) => {
  const { largura, altura } = ORIENTACOES[orientacao].dimensoes;
  const idDoTitulo = `grafico-titulo-${orientacao}`;
  const idDaDescricao = `grafico-descricao-${orientacao}`;

  return (
    <svg
      className={`${estilos.grafico} ${estilos[orientacao]}`}
      viewBox={`0 0 ${largura} ${altura}`}
      role="group"
      aria-labelledby={idDoTitulo}
      aria-describedby={idDaDescricao}
    >
      <title id={idDoTitulo}>Onde e quando cada arquitetura produz o HTML</title>
      <desc id={idDaDescricao}>{DESCRICAO_DO_GRAFICO}</desc>
      <Eixos orientacao={orientacao} />
      <ChegadaDoVisitante orientacao={orientacao} />
      {arquiteturas.map((arquitetura) => (
        <Arquitetura key={arquitetura.ancora} orientacao={orientacao} {...arquitetura} />
      ))}
    </svg>
  );
};

// Both orientations are rendered at build time and CSS picks one, so the right
// chart shows without waiting for JavaScript to measure the screen.
const GraficoEixos = ({ arquiteturas }) => (
  <div>
    <Plano orientacao="paisagem" arquiteturas={arquiteturas} />
    <Plano orientacao="retrato" arquiteturas={arquiteturas} />
  </div>
);

export default GraficoEixos;
