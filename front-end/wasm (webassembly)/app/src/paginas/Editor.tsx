import { transfer } from 'comlink';
import { useRef, useState } from 'react';
import { AreaImagem } from '../componentes/AreaImagem';
import { ControlesOperacao } from '../componentes/ControlesOperacao';
import { ListaOperacoes } from '../componentes/ListaOperacoes';
import { PainelResultado } from '../componentes/PainelResultado';
import { PaletaExtraida } from '../componentes/PaletaExtraida';
import { SeletorArquivo } from '../componentes/SeletorArquivo';
import { descreverErro } from '../arquivo/descreverErro';
import { lerImagem } from '../arquivo/lerImagem';
import { nomearExportacao, salvarPng } from '../arquivo/salvarPng';
import { MensagemErro } from '../componentes/MensagemErro';
import { useProcessador } from '../hooks/useProcessador';
import { executarEmTypeScript } from '../operacoes/executar';
import { montarPaleta } from '../operacoes/montarPaleta';
import { aguardarOuCancelar, OperacaoCancelada } from '../worker/conexao';
import type { CorDominante, Motor, Operacao, Parametros, TemposPorMotor } from '../tipos';
import { formatarDimensoes } from '../medicao/formato';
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
  const [erro, setErro] = useState<string | null>(null);
  const [naThreadPrincipal, setNaThreadPrincipal] = useState(false);
  const [nomeArquivo, setNomeArquivo] = useState('imagem');

  async function abrir(arquivo: File) {
    // A file dropped mid-operation would race the result for the canvas.
    if (processando) return;
    setErro(null);
    let bitmap: ImageBitmap;
    try {
      // Too large or unreadable files are refused here, before the canvas changes.
      bitmap = await lerImagem(arquivo);
    } catch (falha) {
      setErro(descreverErro(falha));
      return;
    }
    const novas = { largura: bitmap.width, altura: bitmap.height };
    setProcessando(true);
    try {
      desenharBitmap(bitmap);
      await enviarParaProcessador(novas);
      setDimensoes(novas);
      setNomeArquivo(arquivo.name);
    } catch (falha) {
      // The canvas already shows the new file but the module could not take
      // it: start over with a clean worker and no image.
      reiniciar();
      setDimensoes(null);
      setErro(descreverErro(falha));
    } finally {
      bitmap.close();
      setTempos({});
      setPaleta(null);
      setProcessando(false);
    }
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

  async function salvar() {
    if (!canvas.current) return;
    try {
      await salvarPng(canvas.current, nomearExportacao(nomeArquivo));
    } catch (falha) {
      setErro(descreverErro(falha));
    }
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
    setErro(null);
    if (naThreadPrincipal) {
      await aplicarNaThreadPrincipal();
      return;
    }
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
      if (falha instanceof OperacaoCancelada) return;
      setErro(descreverErro(falha));
      await recuperarProcessador();
    } finally {
      cancelamento.current = null;
      setProcessando(false);
    }
  }

  /**
   * After a failure the module's state cannot be trusted (a trap may leave
   * memory half-written), so the worker is replaced and the image on the
   * canvas, untouched by the failed operation, is sent again.
   */
  async function recuperarProcessador() {
    if (!dimensoes) return;
    reiniciar();
    try {
      await enviarParaProcessador(dimensoes);
    } catch (falha) {
      setDimensoes(null);
      setErro(descreverErro(falha));
    }
  }

  /**
   * The contrast case for the defence: the same TypeScript, without the
   * worker. While it computes the page cannot paint, scroll or react.
   */
  async function aplicarNaThreadPrincipal() {
    const contexto = canvas.current?.getContext('2d');
    if (!contexto || !dimensoes) return;
    setProcessando(true);
    // Let the progress bar paint once, so the freeze is visible as a frozen bar.
    await new Promise((resolver) => requestAnimationFrame(() => setTimeout(resolver)));
    try {
      const imagem = contexto.getImageData(0, 0, dimensoes.largura, dimensoes.altura);
      const inicio = performance.now();
      const paletaBruta = executarEmTypeScript(operacao, imagem.data, dimensoes.largura, dimensoes.altura, parametros);
      const tempoMs = performance.now() - inicio;
      setTempos((anteriores) => ({ ...anteriores, typescript: tempoMs }));
      if (paletaBruta) {
        setPaleta(montarPaleta(paletaBruta));
        return;
      }
      contexto.putImageData(imagem, 0, 0);
      setPaleta(null);
      // The worker still holds the old pixels.
      await enviarParaProcessador(dimensoes);
    } catch (falha) {
      setErro(descreverErro(falha));
    } finally {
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
      <aside className={`${styles.lateral} ${styles.esquerda}`} aria-label="Arquivo e operações">
        <SeletorArquivo aoEscolher={abrir} desabilitado={processando} />
        <button
          type="button"
          className={styles.salvar}
          onClick={salvar}
          disabled={dimensoes === null || processando}
        >
          Salvar PNG
        </button>
        <ListaOperacoes selecionada={operacao} aoSelecionar={selecionarOperacao} />
      </aside>

      <h1 className="somente-leitor-tela">Editor</h1>
      <AreaImagem
        ref={canvas}
        temImagem={dimensoes !== null}
        descricao={dimensoes ? `${nomeArquivo}, ${formatarDimensoes(dimensoes.largura, dimensoes.altura)} pixels` : ''}
        processando={processando}
        aoSoltarArquivo={abrir}
      >
        {erro && <MensagemErro mensagem={erro} aoFechar={() => setErro(null)} />}
      </AreaImagem>

      <aside className={`${styles.lateral} ${styles.direita}`} aria-label="Parâmetros">
        <ControlesOperacao
          operacao={operacao}
          parametros={parametros}
          aoMudarParametros={mudarParametros}
          motor={motor}
          aoMudarMotor={setMotor}
          naThreadPrincipal={naThreadPrincipal}
          aoMudarThreadPrincipal={setNaThreadPrincipal}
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
