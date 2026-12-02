import { useEffect, useState } from 'react';
import { Editor } from './paginas/Editor';
import { Medicao } from './paginas/Medicao';
import styles from './App.module.css';

type Pagina = 'editor' | 'medicao';

/** Hash routing: the app is served as static files and needs no server routes. */
function lerPagina(): Pagina {
  return window.location.hash === '#/medicao' ? 'medicao' : 'editor';
}

export function App() {
  const [pagina, setPagina] = useState<Pagina>(lerPagina);

  useEffect(() => {
    const aoMudar = () => setPagina(lerPagina());
    window.addEventListener('hashchange', aoMudar);
    return () => window.removeEventListener('hashchange', aoMudar);
  }, []);

  return (
    <div className={styles.aplicacao}>
      <header className={styles.cabecalho}>
        <span className={styles.marca}>Lente</span>
        <nav aria-label="Páginas">
          <ul className={styles.navegacao}>
            <li>
              <a href="#/" aria-current={pagina === 'editor' ? 'page' : undefined}>
                Editor
              </a>
            </li>
            <li>
              <a href="#/medicao" aria-current={pagina === 'medicao' ? 'page' : undefined}>
                Medição
              </a>
            </li>
          </ul>
        </nav>
      </header>
      <main className={styles.conteudo}>{pagina === 'editor' ? <Editor /> : <Medicao />}</main>
    </div>
  );
}
