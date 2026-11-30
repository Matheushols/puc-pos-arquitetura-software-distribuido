import { BrowserRouter, Route, Routes } from 'react-router';
import { Layout } from './componentes/Layout';
import { Inicio } from './paginas/Inicio';

export function App() {
  return (
    <BrowserRouter>
      <Routes>
        <Route element={<Layout />}>
          <Route index element={<Inicio />} />
        </Route>
      </Routes>
    </BrowserRouter>
  );
}
