import { lazy, Suspense } from 'react';
import { Route, Routes, useLocation } from 'react-router';
import { LimiteErro } from './componentes/LimiteErro/LimiteErro';
import EventoDetalhe from './routes/EventoDetalhe';
import NaoEncontrado from './routes/NaoEncontrado';
import PainelIndex from './routes/PainelIndex';
import PainelLayout from './routes/PainelLayout';

// Code splitting by route: this chunk is only downloaded when /sobre is visited.
const Sobre = lazy(() => import('./routes/Sobre'));

function CarregandoRota() {
  return (
    <p role="status" style={{ padding: 'var(--espaco-6)', color: 'var(--texto-suave)' }}>
      carregando…
    </p>
  );
}

export default function App() {
  const { pathname } = useLocation();
  // Changing top-level section resets the boundary, so an error does not stick across views.
  const secao = pathname.startsWith('/sobre') ? 'sobre' : 'painel';

  return (
    <LimiteErro key={secao}>
      <Suspense fallback={<CarregandoRota />}>
        <Routes>
          {/* Nested routes: the layout stays mounted, only the <Outlet> swaps. */}
          <Route path="/" element={<PainelLayout />}>
            <Route index element={<PainelIndex />} />
            <Route path="evento/:id" element={<EventoDetalhe />} />
          </Route>
          <Route path="/sobre" element={<Sobre />} />
          <Route path="*" element={<NaoEncontrado />} />
        </Routes>
      </Suspense>
    </LimiteErro>
  );
}
