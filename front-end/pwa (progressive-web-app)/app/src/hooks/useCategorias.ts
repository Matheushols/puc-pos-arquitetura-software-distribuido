import { listarCategorias } from '../servicos/catalogo';
import type { Categoria } from '../tipos/dominio';
import { useRecurso } from './useRecurso';

// The rail must never block the page: if categories fail, the grid still shows.
export function useCategorias(): Categoria[] | undefined {
  const categorias = useRecurso('categorias', listarCategorias);
  return categorias.situacao === 'pronto' ? categorias.dados : undefined;
}
