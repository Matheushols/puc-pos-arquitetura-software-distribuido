import { useRef, useState } from 'react';
import { AreaImagem } from '../componentes/AreaImagem';
import { SeletorArquivo } from '../componentes/SeletorArquivo';
import { calcularMegapixels, lerImagem } from '../arquivo/lerImagem';
import { formatarDimensoes, formatarMegapixels } from '../medicao/formato';
import styles from './Editor.module.css';

interface Dimensoes {
  largura: number;
  altura: number;
}

export function Editor() {
  const canvas = useRef<HTMLCanvasElement>(null);
  const [dimensoes, setDimensoes] = useState<Dimensoes | null>(null);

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

  return (
    <div className={styles.editor}>
      <aside className={styles.lateral} aria-label="Arquivo">
        <SeletorArquivo aoEscolher={abrir} />
      </aside>

      <AreaImagem ref={canvas} temImagem={dimensoes !== null} aoSoltarArquivo={abrir} />

      <aside className={styles.lateral} aria-label="Parâmetros" />

      <footer className={styles.rodape}>
        {dimensoes
          ? `${formatarMegapixels(calcularMegapixels(dimensoes.largura, dimensoes.altura))} · ${formatarDimensoes(dimensoes.largura, dimensoes.altura)}`
          : 'Nenhuma imagem aberta'}
      </footer>
    </div>
  );
}
