import { transfer } from 'comlink';
import { useRef, useState } from 'react';
import { AreaImagem } from '../componentes/AreaImagem';
import { ControlesOperacao } from '../componentes/ControlesOperacao';
import { ListaOperacoes } from '../componentes/ListaOperacoes';
import { PainelResultado } from '../componentes/PainelResultado';
import { SeletorArquivo } from '../componentes/SeletorArquivo';
import { lerImagem } from '../arquivo/lerImagem';
import { useProcessador } from '../hooks/useProcessador';
import type { Operacao } from '../tipos';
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
  const [tempoMs, setTempoMs] = useState<number | null>(null);
  const conexao = useProcessador();

  async function abrir(arquivo: File) {
    const bitmap = await lerImagem(arquivo);
    desenharBitmap(bitmap);
    const novas = { largura: bitmap.width, altura: bitmap.height };
    bitmap.close();
    await enviarParaProcessador(novas);
    setDimensoes(novas);
    setTempoMs(null);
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

  async function aplicar() {
    const processador = conexao.current?.processador;
    const contexto = canvas.current?.getContext('2d');
    if (!processador || !contexto || !dimensoes) return;
    setProcessando(true);
    try {
      const resultado = await processador.aplicar(operacao);
      setTempoMs(resultado.tempoMs);
      contexto.putImageData(new ImageData(resultado.pixels, dimensoes.largura, dimensoes.altura), 0, 0);
    } finally {
      setProcessando(false);
    }
  }

  return (
    <div className={styles.editor}>
      <aside className={styles.lateral} aria-label="Arquivo e operações">
        <SeletorArquivo aoEscolher={abrir} desabilitado={processando} />
        <ListaOperacoes selecionada={operacao} aoSelecionar={setOperacao} />
      </aside>

      <AreaImagem ref={canvas} temImagem={dimensoes !== null} processando={processando} aoSoltarArquivo={abrir} />

      <aside className={styles.lateral} aria-label="Parâmetros">
        <ControlesOperacao podeAplicar={dimensoes !== null && !processando} aoAplicar={aplicar} />
      </aside>

      <footer className={styles.rodape}>
        {dimensoes ? (
          <PainelResultado largura={dimensoes.largura} altura={dimensoes.altura} tempoMs={tempoMs} />
        ) : (
          'Nenhuma imagem aberta'
        )}
      </footer>
    </div>
  );
}
