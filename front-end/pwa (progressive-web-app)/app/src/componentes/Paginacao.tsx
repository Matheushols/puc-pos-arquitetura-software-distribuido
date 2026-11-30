import { Link, useSearchParams } from 'react-router';
import estilos from './Paginacao.module.css';

interface PropriedadesPaginacao {
  pagina: number;
  totalPaginas: number;
}

export function Paginacao({ pagina, totalPaginas }: PropriedadesPaginacao) {
  const [parametros] = useSearchParams();
  if (totalPaginas <= 1) return null;

  const enderecoDaPagina = (numero: number) => {
    const novos = new URLSearchParams(parametros);
    novos.set('pagina', String(numero));
    return `?${novos.toString()}`;
  };

  return (
    <nav className={estilos.paginacao} aria-label="Paginação">
      {pagina > 1 ? (
        <Link to={enderecoDaPagina(pagina - 1)} className={estilos.botao}>
          Anterior
        </Link>
      ) : (
        <span className={estilos.desabilitado}>Anterior</span>
      )}
      <span className={estilos.posicao} aria-current="page">
        Página {pagina} de {totalPaginas}
      </span>
      {pagina < totalPaginas ? (
        <Link to={enderecoDaPagina(pagina + 1)} className={estilos.botao}>
          Próxima
        </Link>
      ) : (
        <span className={estilos.desabilitado}>Próxima</span>
      )}
    </nav>
  );
}
