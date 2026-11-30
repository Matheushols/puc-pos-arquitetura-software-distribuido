import { use } from 'react';
import { CarrinhoContexto, type ValorCarrinho } from '../carrinho/CarrinhoContexto';

export function useCarrinho(): ValorCarrinho {
  const carrinho = use(CarrinhoContexto);
  if (!carrinho) throw new Error('useCarrinho precisa estar dentro de ProvedorCarrinho');
  return carrinho;
}
