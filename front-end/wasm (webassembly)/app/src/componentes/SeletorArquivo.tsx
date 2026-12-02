import { useRef } from 'react';
import styles from './SeletorArquivo.module.css';

interface Propriedades {
  aoEscolher: (arquivo: File) => void;
  desabilitado?: boolean;
}

export function SeletorArquivo({ aoEscolher, desabilitado = false }: Propriedades) {
  const entrada = useRef<HTMLInputElement>(null);

  function aoMudar(evento: React.ChangeEvent<HTMLInputElement>) {
    const arquivo = evento.target.files?.[0];
    // Reset so picking the same file twice still fires a change.
    evento.target.value = '';
    if (arquivo) aoEscolher(arquivo);
  }

  return (
    <>
      <button type="button" className={styles.botao} onClick={() => entrada.current?.click()} disabled={desabilitado}>
        Abrir imagem
      </button>
      <input
        ref={entrada}
        className="somente-leitor-tela"
        type="file"
        accept="image/*"
        tabIndex={-1}
        aria-hidden="true"
        onChange={aoMudar}
      />
    </>
  );
}
