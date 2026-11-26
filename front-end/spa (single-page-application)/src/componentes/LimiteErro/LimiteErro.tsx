import { Component, type ErrorInfo, type ReactNode } from 'react';
import estilos from './LimiteErro.module.css';

interface Props {
  children: ReactNode;
}

interface Estado {
  erro: Error | null;
}

/**
 * In an SPA one uncaught exception would blank the whole screen, a risk the
 * MPA never had. This boundary contains it and offers a way back.
 * Error boundaries still require a class component in React 18.
 */
export class LimiteErro extends Component<Props, Estado> {
  state: Estado = { erro: null };

  static getDerivedStateFromError(erro: Error): Estado {
    return { erro };
  }

  componentDidCatch(erro: Error, info: ErrorInfo) {
    console.error('Unhandled error in the route tree', erro, info.componentStack);
  }

  render() {
    if (!this.state.erro) return this.props.children;

    return (
      <main className={estilos.erro}>
        <h1>Algo saiu do previsto</h1>
        <p>Uma parte da interface falhou. Os dados não foram perdidos: recarregar costuma resolver.</p>
        <div className={estilos.acoes}>
          <button type="button" onClick={() => window.location.reload()}>
            Recarregar
          </button>
          <a href="/">Voltar ao painel</a>
        </div>
      </main>
    );
  }
}
