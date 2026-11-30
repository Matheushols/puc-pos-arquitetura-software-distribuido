import { useEffect, useRef } from 'react';
import { Link } from 'react-router';
import { useOnline } from '../hooks/useOnline';
import estilos from './IndisponivelOffline.module.css';

interface PropriedadesIndisponivel {
  titulo: string;
  aoReconectar: () => void;
  ehTituloDaPagina?: boolean;
}

/*
 * Shown when something was never visited and the network is gone, instead of
 * a browser error. It points to what does work offline and retries on its own
 * when the connection comes back.
 */
export function IndisponivelOffline({ titulo, aoReconectar, ehTituloDaPagina = false }: PropriedadesIndisponivel) {
  const estaOnline = useOnline();
  const estavaOnline = useRef(estaOnline);
  const Titulo = ehTituloDaPagina ? 'h1' : 'h2';

  // Retries only on the offline-to-online transition. Retrying whenever
  // "online" is true would loop forever when the browser reports a network
  // that cannot actually reach the catalog.
  useEffect(() => {
    if (estaOnline && !estavaOnline.current) aoReconectar();
    estavaOnline.current = estaOnline;
  }, [estaOnline, aoReconectar]);

  return (
    <section className={estilos.quadro} role="alert">
      <Titulo className={estilos.titulo}>{titulo}</Titulo>
      <p className={estilos.texto}>
        Sem conexão, só aparece o que já foi aberto neste aparelho. Esta página ainda não foi visitada, então não há
        cópia guardada. Ela carrega sozinha quando a conexão voltar.
      </p>
      <nav className={estilos.acoes} aria-label="Disponível sem conexão">
        <Link to="/offline" className={estilos.principal}>
          Ver o que está disponível offline
        </Link>
        <Link to="/carrinho" className={estilos.secundaria}>
          Abrir o carrinho
        </Link>
      </nav>
    </section>
  );
}
