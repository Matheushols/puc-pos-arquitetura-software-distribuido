import styles from './App.module.css';
import { Editor } from './paginas/Editor';

export function App() {
  return (
    <div className={styles.aplicacao}>
      <header className={styles.cabecalho}>
        <span className={styles.marca}>Lente</span>
      </header>
      <main className={styles.conteudo}>
        <Editor />
      </main>
    </div>
  );
}
