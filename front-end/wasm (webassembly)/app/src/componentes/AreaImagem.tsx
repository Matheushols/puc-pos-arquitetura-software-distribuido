import { useState, type ReactNode, type Ref } from 'react';
import { BarraProgresso } from './BarraProgresso';
import styles from './AreaImagem.module.css';

interface Propriedades {
  ref: Ref<HTMLCanvasElement>;
  temImagem: boolean;
  /** Spoken name of the image, e.g. file and dimensions. */
  descricao: string;
  processando: boolean;
  aoSoltarArquivo: (arquivo: File) => void;
  /** Notices shown over the image, such as an error. */
  children?: ReactNode;
}

export function AreaImagem({ ref, temImagem, descricao, processando, aoSoltarArquivo, children }: Propriedades) {
  const [arrastando, setArrastando] = useState(false);

  function aoSoltar(evento: React.DragEvent) {
    evento.preventDefault();
    setArrastando(false);
    const arquivo = evento.dataTransfer.files[0];
    if (arquivo) aoSoltarArquivo(arquivo);
  }

  return (
    <section
      className={styles.area}
      data-arrastando={arrastando || undefined}
      aria-label="Imagem"
      aria-busy={processando}
      onDragOver={(evento) => {
        evento.preventDefault();
        setArrastando(true);
      }}
      onDragLeave={() => setArrastando(false)}
      onDrop={aoSoltar}
    >
      <BarraProgresso ativa={processando} />
      {children}
      <canvas ref={ref} className={styles.canvas} hidden={!temImagem} role="img" aria-label={descricao} />
      {!temImagem && (
        <p className={styles.vazio}>
          Abra ou arraste uma imagem para cá.
          <br />
          Ela é processada aqui mesmo e não é enviada para lugar nenhum.
        </p>
      )}
    </section>
  );
}
