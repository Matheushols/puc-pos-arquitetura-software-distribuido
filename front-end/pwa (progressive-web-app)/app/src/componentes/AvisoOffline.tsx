import { Link } from 'react-router';
import { useOnline } from '../hooks/useOnline';
import estilos from './AvisoOffline.module.css';

export function AvisoOffline() {
  const estaOnline = useOnline();

  return (
    <div role="status" aria-live="polite">
      {!estaOnline && (
        <p className={estilos.aviso}>
          Você está sem conexão. O catálogo já visitado e o carrinho continuam funcionando.{' '}
          <Link to="/offline">Ver o que está disponível</Link>
        </p>
      )}
    </div>
  );
}
