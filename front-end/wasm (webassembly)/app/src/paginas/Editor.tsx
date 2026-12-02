import { transfer } from 'comlink';
import { useRef, useState } from 'react';
import { AreaImagem } from '../componentes/AreaImagem';
import { ControlesOperacao } from '../componentes/ControlesOperacao';
import { ListaOperacoes } from '../componentes/ListaOperacoes';
import { PainelResultado } from '../componentes/PainelResultado';
import { PaletaExtraida } from '../componentes/PaletaExtraida';
import { SeletorArquivo } from '../componentes/SeletorArquivo';
import { lerImagem } from '../arquivo/lerImagem';
import { useProcessador } from '../hooks/useProcessador';
import { aguardarOuCancelar, OperacaoCancelada } from '../worker/conexao';
import type { CorDominante, Motor, Operacao, Parametros, TemposPorMotor } from '../tipos';
import styles from './Editor.module.css';

interface Dimensoes {
  largura: number;
  altura: number;
}

export function Editor() {
  const canvas = useRef<HTMLCanvasElement>(null);
  const [dimensoes, setDimensoes] = useState<Dimensoes | null>(null);
  const [operacao, setOperacao] = useState<Operacao>('cinza');
  const [processando, setProcessando] = useState(false);
  const [motor, setMotor] = useState<Motor>('webassembly');
  const [parametros, setParametros] = useState<Parametros>({ raio: 8, cores: 8 });
  const [paleta, setPaleta] = useState<CorDominante[] | null>(null);
  const [tempos, setTempos] = useState<TemposPorMotor>({});
  const { conexao, reiniciar } = useProcessador();
  const cancelamento = useRef<AbortController | null>(null);

  async function abrir(arquivo: File) {
    const bitmap = await lerImagem(arquivo);
    desenharBitmap(bitmap);
    const novas = { largura: bitmap.width, altura: bitmap.height };
    bitmap.close();
    await enviarParaProcessador(novas);
    setDimensoes(novas);
    setTempos({});
    setPaleta(null);
  }

  function desenharBitmap(bitmap: ImageBitmap) {
    const elemento = canvas.current;
    if (!elemento) return;
    elemento.width = bitmap.width;
    elemento.height = bitmap.height;
    elemento.getContext('2d')?.drawImage(bitmap, 0, 0);
  }

  /** Transfers the canvas pixels to the worker: no clone on the way. */
  async function enviarParaProcessador({ largura, altura }: Dimensoes) {
    const processador = conexao.current?.processador;
    const contexto = canvas.current?.getContext('2d');
    if (!processador || !contexto) return;
    const { data } = contexto.getImageData(0, 0, largura, altura);
    await processador.carregar(transfer(data, [data.buffer]), largura, altura);
  }

  /** Times only compare when they belong to the same operation. */
  function selecionarOperacao(nova: Operacao) {
    setOperacao(nova);
    setTempos({});
  }

  function mudarParametros(novos: Parametros) {
    setParametros(novos);
    setTempos({});
  }

  async function aplicar() {
    const processador = conexao.current?.processador;
    const contexto = canvas.current?.getContext('2d');
    if (!processador || !contexto || !dimensoes) return;
    const controle = new AbortController();
    cancelamento.current = controle;
    setProcessando(true);
    try {
      const resultado = await aguardarOuCancelar(processador.aplicar(operacao, motor, parametros), controle.signal);
      setTempos((anteriores) => ({ ...anteriores, [motor]: resultado.tempoMs }));
      if (resultado.paleta) setPaleta(resultado.paleta);
      if (resultado.pixels) {
        contexto.putImageData(new ImageData(resultado.pixels, dimensoes.largura, dimensoes.altura), 0, 0);
        // The colours on screen changed, so an earlier palette no longer describes them.
        setPaleta(null);
      }
    } catch (falha) {
      if (!(falha instanceof OperacaoCancelada)) throw falha;
    } finally {
      cancelamento.current = null;
      setProcessando(false);
    }
  }

  /**
   * Terminates the worker mid-computation and starts a fresh one. The canvas
   * still shows the image from before the operation, so it is sent again.
   */
  async function cancelar() {
    if (!dimensoes) return;
    cancelamento.current?.abort();
    reiniciar();
    await enviarParaProcessador(dimensoes);
  }

  return (
    <div className={styles.editor}>
      <aside className={styles.lateral} aria-label="Arquivo e operações">
        <SeletorArquivo aoEscolher={abrir} desabilitado={processando} />
        <ListaOperacoes selecionada={operacao} aoSelecionar={selecionarOperacao} />
      </aside>

      <AreaImagem ref={canvas} temImagem={dimensoes !== null} processando={processando} aoSoltarArquivo={abrir} />

      <aside className={styles.lateral} aria-label="Parâmetros">
        <ControlesOperacao
          operacao={operacao}
          parametros={parametros}
          aoMudarParametros={mudarParametros}
          motor={motor}
          aoMudarMotor={setMotor}
          podeAplicar={dimensoes !== null}
          processando={processando}
          aoAplicar={aplicar}
          aoCancelar={cancelar}
        />
        {paleta && <PaletaExtraida cores={paleta} />}
      </aside>

      <footer className={styles.rodape}>
        {dimensoes ? (
          <PainelResultado largura={dimensoes.largura} altura={dimensoes.altura} tempos={tempos} />
        ) : (
          'Nenhuma imagem aberta'
        )}
      </footer>
    </div>
  );
}
