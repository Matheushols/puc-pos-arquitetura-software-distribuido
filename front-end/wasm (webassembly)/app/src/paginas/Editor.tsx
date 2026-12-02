import { useRef, useState } from 'react';
import { AreaImagem } from '../componentes/AreaImagem';
import { ControlesOperacao } from '../componentes/ControlesOperacao';
import { ListaOperacoes } from '../componentes/ListaOperacoes';
import { SeletorArquivo } from '../componentes/SeletorArquivo';
import { calcularMegapixels, lerImagem } from '../arquivo/lerImagem';
import { formatarDimensoes, formatarMegapixels } from '../medicao/formato';
import { converterEmCinza } from '../operacoes/cinza';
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

  async function abrir(arquivo: File) {
    const bitmap = await lerImagem(arquivo);
    desenharBitmap(bitmap);
    setDimensoes({ largura: bitmap.width, altura: bitmap.height });
    bitmap.close();
  }

  function desenharBitmap(bitmap: ImageBitmap) {
    const elemento = canvas.current;
    if (!elemento) return;
    elemento.width = bitmap.width;
    elemento.height = bitmap.height;
    elemento.getContext('2d')?.drawImage(bitmap, 0, 0);
  }

  function aplicar() {
    const contexto = canvas.current?.getContext('2d');
    if (!contexto || !dimensoes) return;
    const imagem = contexto.getImageData(0, 0, dimensoes.largura, dimensoes.altura);
    converterEmCinza(imagem.data);
    contexto.putImageData(imagem, 0, 0);
  }

  return (
    <div className={styles.editor}>
      <aside className={styles.lateral} aria-label="Arquivo e operações">
        <SeletorArquivo aoEscolher={abrir} />
        <ListaOperacoes selecionada={operacao} aoSelecionar={setOperacao} />
      </aside>

      <AreaImagem ref={canvas} temImagem={dimensoes !== null} aoSoltarArquivo={abrir} />

      <aside className={styles.lateral} aria-label="Parâmetros">
        <ControlesOperacao podeAplicar={dimensoes !== null} aoAplicar={aplicar} />
      </aside>

      <footer className={styles.rodape}>
        {dimensoes
          ? `${formatarMegapixels(calcularMegapixels(dimensoes.largura, dimensoes.altura))} · ${formatarDimensoes(dimensoes.largura, dimensoes.altura)}`
          : 'Nenhuma imagem aberta'}
      </footer>
    </div>
  );
}
