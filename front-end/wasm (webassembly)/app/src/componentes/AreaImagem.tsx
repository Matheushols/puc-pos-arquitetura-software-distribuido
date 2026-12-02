import { useState, type Ref } from 'react';
import styles from './AreaImagem.module.css';

interface Propriedades {
  ref: Ref<HTMLCanvasElement>;
  temImagem: boolean;
  aoSoltarArquivo: (arquivo: File) => void;
}

export function AreaImagem({ ref, temImagem, aoSoltarArquivo }: Propriedades) {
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
      onDragOver={(evento) => {
        evento.preventDefault();
        setArrastando(true);
      }}
      onDragLeave={() => setArrastando(false)}
      onDrop={aoSoltar}
    >
      <canvas ref={ref} className={styles.canvas} hidden={!temImagem} />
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
