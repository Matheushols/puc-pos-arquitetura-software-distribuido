import { BrowserRouter, Route, Routes } from 'react-router';
import { ProvedorCarrinho } from './carrinho/CarrinhoContexto';
import { Layout } from './componentes/Layout';
import { Busca } from './paginas/Busca';
import { Carrinho } from './paginas/Carrinho';
import { Categoria } from './paginas/Categoria';
import { Inicio } from './paginas/Inicio';
import { Offline } from './paginas/Offline';
import { Produto } from './paginas/Produto';

export function App() {
  return (
    <ProvedorCarrinho>
      <BrowserRouter>
        <Routes>
          <Route element={<Layout />}>
            <Route index element={<Inicio />} />
            <Route path="categoria/:slug" element={<Categoria />} />
            <Route path="busca" element={<Busca />} />
            <Route path="produto/:id" element={<Produto />} />
            <Route path="carrinho" element={<Carrinho />} />
            <Route path="offline" element={<Offline />} />
          </Route>
        </Routes>
      </BrowserRouter>
    </ProvedorCarrinho>
  );
}
