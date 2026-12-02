import { useRef, useState } from 'react';
import { GraficoComparacao } from '../componentes/GraficoComparacao';
import { useProcessador } from '../hooks/useProcessador';
import { descreverContexto, lerContexto } from '../medicao/contexto';
import {
  CASOS_DE_TESTE,
  EXECUCOES_DESCARTADAS,
  EXECUCOES_MEDIDAS,
  executarBateria,
  TAMANHOS_DE_TESTE,
  type Progresso,
} from '../medicao/executor';
import { formatarRazao } from '../medicao/formato';
import {
  buscarResultado,
  calcularGanho,
  descreverResultado,
  formatarTabelaMarkdown,
  registrarResultado,
  ROTULOS_CAMINHO,
  type TabelaResultados,
} from '../medicao/resultados';
import type { Caminho } from '../medicao/tipos';
import styles from './Medicao.module.css';

const CAMINHOS: readonly Caminho[] = ['typescript', 'webassembly'];

export function Medicao() {
  const conexao = useProcessador();
  const [resultados, setResultados] = useState<TabelaResultados>(new Map());
  const [progresso, setProgresso] = useState<Progresso | null>(null);
  const [executando, setExecutando] = useState(false);
  const [erro, setErro] = useState<string | null>(null);
  const [copiado, setCopiado] = useState(false);
  const cancelamento = useRef<AbortController | null>(null);
  const [contexto] = useState(lerContexto);

  async function executar() {
    const processador = conexao.current?.processador;
    if (!processador) return;
    const controle = new AbortController();
    cancelamento.current = controle;
    setResultados(new Map());
    setErro(null);
    setCopiado(false);
    setExecutando(true);
    try {
      await executarBateria({
        processador,
        caminhos: CAMINHOS,
        sinal: controle.signal,
        aoProgredir: setProgresso,
        aoMedir: (resultado) => setResultados((anteriores) => registrarResultado(anteriores, resultado)),
      });
    } catch (falha) {
      if (!controle.signal.aborted) setErro(falha instanceof Error ? falha.message : String(falha));
    } finally {
      setExecutando(false);
      cancelamento.current = null;
    }
  }

  function cancelar() {
    cancelamento.current?.abort();
    setProgresso((atual) => (atual ? { ...atual, descricao: 'Cancelada' } : atual));
  }

  async function copiarMarkdown() {
    const texto = `${formatarTabelaMarkdown(resultados, CAMINHOS)}\n\n${descreverContexto(contexto)}`;
    await navigator.clipboard.writeText(texto);
    setCopiado(true);
  }

  return (
    <div className={styles.medicao}>
      <header className={styles.topo}>
        <div className={styles.introducao}>
          <h1 className={styles.titulo}>Medição</h1>
          <p className={styles.texto}>
            As três operações, em {TAMANHOS_DE_TESTE.length} tamanhos de imagem sintética, em cada caminho.{' '}
            {EXECUCOES_DESCARTADAS + EXECUCOES_MEDIDAS} execuções por combinação: a primeira paga o aquecimento e é
            descartada, e das outras {EXECUCOES_MEDIDAS} fica a mediana. No WebAssembly, o tempo inclui a travessia
            dos pixels para dentro e para fora do módulo.
          </p>
          <p className={styles.contexto}>
            <span className={styles.rotulo}>Máquina</span> {descreverContexto(contexto)}
          </p>
        </div>
        <div className={styles.acoes}>
          {executando ? (
            <button type="button" className={styles.secundario} onClick={cancelar}>
              Cancelar
            </button>
          ) : (
            <button type="button" className={styles.primario} onClick={executar}>
              Executar bateria
            </button>
          )}
          <button
            type="button"
            className={styles.secundario}
            onClick={copiarMarkdown}
            disabled={executando || resultados.size === 0}
          >
            {copiado ? 'Copiado' : 'Copiar como Markdown'}
          </button>
        </div>
      </header>

      <p className={styles.progresso} role="status" aria-live="polite">
        {progresso && `${progresso.descricao} · ${progresso.concluidas} de ${progresso.total} combinações`}
      </p>
      {erro && (
        <p className={styles.erro} role="alert">
          {erro}
        </p>
      )}

      <div className={styles.tabelaRolavel}>
        <table className={styles.tabela}>
          <caption className="somente-leitor-tela">Mediana por operação, tamanho e caminho</caption>
          <thead>
            <tr>
              <th scope="col">Operação</th>
              <th scope="col">Tamanho</th>
              {CAMINHOS.map((caminho) => (
                <th key={caminho} scope="col" className={styles.numero}>
                  {ROTULOS_CAMINHO[caminho]}
                  {caminho === 'webassembly' && <span className={styles.subtitulo}>cálculo + travessia</span>}
                </th>
              ))}
              <th scope="col" className={styles.numero}>
                Ganho
              </th>
            </tr>
          </thead>
          <tbody>
            {CASOS_DE_TESTE.flatMap((caso) =>
              TAMANHOS_DE_TESTE.map((tamanho) => {
                const ganho = calcularGanho(resultados, caso.operacao, tamanho.rotulo);
                return (
                  <tr key={`${caso.operacao}-${tamanho.rotulo}`}>
                    <th scope="row">{caso.rotulo}</th>
                    <td>{tamanho.rotulo}</td>
                    {CAMINHOS.map((caminho) => (
                      <td key={caminho} className={styles.numero}>
                        {descreverResultado(buscarResultado(resultados, caso.operacao, tamanho.rotulo, caminho))}
                      </td>
                    ))}
                    <td className={styles.numero} data-perdeu={ganho !== null && ganho < 1 ? '' : undefined}>
                      {ganho === null ? '—' : formatarRazao(ganho)}
                    </td>
                  </tr>
                );
              }),
            )}
          </tbody>
        </table>
      </div>

      <GraficoComparacao resultados={resultados} caminhos={CAMINHOS} />
    </div>
  );
}
