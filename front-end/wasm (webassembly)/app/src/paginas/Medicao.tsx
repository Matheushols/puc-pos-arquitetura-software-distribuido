import { useEffect, useRef, useState } from 'react';
import { CustoModulo } from '../componentes/CustoModulo';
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
  formatarModuloMarkdown,
  formatarTabelaMarkdown,
  registrarResultado,
  ROTULOS_CAMINHO,
  type TabelaResultados,
} from '../medicao/resultados';
import type { TamanhoModulo } from '../medicao/modulo';
import { ENDERECO_SERVIDOR, verificarServidor } from '../medicao/servidor';
import type { Caminho } from '../medicao/tipos';
import styles from './Medicao.module.css';

const CAMINHOS_LOCAIS: readonly Caminho[] = ['typescript', 'webassembly'];
const CAMINHOS_COM_SERVIDOR: readonly Caminho[] = [...CAMINHOS_LOCAIS, 'servidor'];

type EstadoServidor = 'verificando' | 'disponivel' | 'indisponivel';

export function Medicao() {
  const { conexao, reiniciar } = useProcessador();
  const [resultados, setResultados] = useState<TabelaResultados>(new Map());
  const [progresso, setProgresso] = useState<Progresso | null>(null);
  const [executando, setExecutando] = useState(false);
  const [erro, setErro] = useState<string | null>(null);
  const [copiado, setCopiado] = useState(false);
  const cancelamento = useRef<AbortController | null>(null);
  const [contexto] = useState(lerContexto);
  const [estadoServidor, setEstadoServidor] = useState<EstadoServidor>('verificando');
  const [incluirServidor, setIncluirServidor] = useState(true);
  const [caminhosMedidos, setCaminhosMedidos] = useState<readonly Caminho[]>(CAMINHOS_LOCAIS);

  useEffect(() => {
    let ativo = true;
    verificarServidor().then((disponivel) => {
      if (ativo) setEstadoServidor(disponivel ? 'disponivel' : 'indisponivel');
    });
    return () => {
      ativo = false;
    };
  }, []);

  const [tamanhoModulo, setTamanhoModulo] = useState<TamanhoModulo | null>(null);

  useEffect(() => {
    let ativo = true;
    conexao.current?.processador
      .medirModulo()
      .then((tamanho) => {
        if (ativo) setTamanhoModulo(tamanho);
      })
      .catch((falha: unknown) => console.error('Falha ao medir o módulo', falha));
    return () => {
      ativo = false;
    };
  }, [conexao]);

  const servidorNaBateria = incluirServidor && estadoServidor === 'disponivel';

  async function executar() {
    const processador = conexao.current?.processador;
    if (!processador) return;
    const controle = new AbortController();
    cancelamento.current = controle;
    setResultados(new Map());
    setErro(null);
    setCopiado(false);
    setExecutando(true);
    const caminhos = servidorNaBateria ? CAMINHOS_COM_SERVIDOR : CAMINHOS_LOCAIS;
    setCaminhosMedidos(caminhos);
    try {
      await executarBateria({
        processador,
        caminhos,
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

  /** A sample can take seconds; terminating the worker stops it at once. */
  function cancelar() {
    cancelamento.current?.abort();
    reiniciar();
    setProgresso((atual) => (atual ? { ...atual, descricao: 'Cancelada' } : atual));
  }

  async function copiarMarkdown() {
    const partes = [formatarTabelaMarkdown(resultados, caminhosMedidos), descreverContexto(contexto)];
    if (tamanhoModulo) partes.push(formatarModuloMarkdown(tamanhoModulo));
    const texto = partes.join('\n\n');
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
          <label className={styles.opcao}>
            <input
              type="checkbox"
              checked={servidorNaBateria}
              disabled={executando || estadoServidor !== 'disponivel'}
              onChange={(evento) => setIncluirServidor(evento.target.checked)}
            />
            <span>
              Incluir a coluna do servidor ({ENDERECO_SERVIDOR}).{' '}
              {estadoServidor === 'indisponivel' &&
                'Servidor fora do ar: rode medicao/servidor para medir o caminho convencional. '}
              Só a imagem sintética é enviada; o editor nunca usa o servidor.
            </span>
          </label>
        </div>
        <div className={styles.acoes}>
          {/* One element, so focus stays on it when the run starts or ends. */}
          <button
            type="button"
            className={executando ? styles.secundario : styles.primario}
            onClick={executando ? cancelar : executar}
          >
            {executando ? 'Cancelar' : 'Executar bateria'}
          </button>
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
              {caminhosMedidos.map((caminho) => (
                <th key={caminho} scope="col" className={styles.numero}>
                  {ROTULOS_CAMINHO[caminho]}
                  {caminho === 'webassembly' && <span className={styles.subtitulo}>cálculo + travessia</span>}
                  {caminho === 'servidor' && <span className={styles.subtitulo}>cálculo + rede</span>}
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
                    {caminhosMedidos.map((caminho) => (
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

      <GraficoComparacao resultados={resultados} caminhos={caminhosMedidos} />

      <CustoModulo tamanho={tamanhoModulo} resultados={resultados} />
    </div>
  );
}
