import { StrictMode } from 'react';
import { createRoot } from 'react-dom/client';
import { BrowserRouter } from 'react-router';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import '@fontsource/ibm-plex-sans/400.css';
import '@fontsource/ibm-plex-sans/500.css';
import '@fontsource/ibm-plex-sans/600.css';
import './estilos/global.css';
import App from './App';
import { PreferenciasProvider } from './store/PreferenciasContext';

const queryClient = new QueryClient({
  defaultOptions: {
    queries: {
      // A monitoring panel refreshes on its own schedule, not on every focus change.
      refetchOnWindowFocus: false,
      retryDelay: (tentativa) => Math.min(1_000 * 2 ** tentativa, 15_000),
    },
  },
});

const raiz = document.getElementById('root');
if (!raiz) throw new Error('Missing #root element in index.html');

createRoot(raiz).render(
  <StrictMode>
    <QueryClientProvider client={queryClient}>
      <PreferenciasProvider>
        <BrowserRouter>
          <App />
        </BrowserRouter>
      </PreferenciasProvider>
    </QueryClientProvider>
  </StrictMode>,
);
