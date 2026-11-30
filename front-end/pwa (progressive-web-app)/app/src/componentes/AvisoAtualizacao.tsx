import { useRegisterSW } from 'virtual:pwa-register/react';
import estilos from './AvisoAtualizacao.module.css';

// An installed app can stay open for days, so it asks the server for a new
// worker every hour instead of only on navigation.
const INTERVALO_VERIFICACAO_MS = 60 * 60 * 1000;

function verificarPeriodicamente(_url: string, registro: ServiceWorkerRegistration | undefined) {
  if (!registro) return;
  setInterval(() => {
    if (navigator.onLine) registro.update().catch(() => undefined);
  }, INTERVALO_VERIFICACAO_MS);
}

function avisarFalhaDeRegistro(erro: unknown) {
  console.error('Service worker não registrado', erro);
}

/*
 * The update must be visible. A new worker installs in the background and
 * then waits; without this notice it would only take over once every tab is
 * closed, which on an installed app may mean never.
 */
export function AvisoAtualizacao() {
  const {
    needRefresh: [temVersaoNova, setTemVersaoNova],
    offlineReady: [estaProntoOffline, setEstaProntoOffline],
    updateServiceWorker: ativarVersaoNova,
  } = useRegisterSW({
    onRegisteredSW: verificarPeriodicamente,
    onRegisterError: avisarFalhaDeRegistro,
  });

  if (temVersaoNova) {
    return (
      <div className={estilos.aviso} role="status">
        <p>Há uma versão nova do Bazar.</p>
        <div className={estilos.acoes}>
          <button type="button" className={estilos.principal} onClick={() => ativarVersaoNova(true)}>
            Recarregar
          </button>
          <button type="button" className={estilos.secundaria} onClick={() => setTemVersaoNova(false)}>
            Agora não
          </button>
        </div>
      </div>
    );
  }

  if (estaProntoOffline) {
    return (
      <div className={estilos.aviso} role="status">
        <p>Loja pronta para uso sem conexão.</p>
        <div className={estilos.acoes}>
          <button type="button" className={estilos.secundaria} onClick={() => setEstaProntoOffline(false)}>
            Fechar
          </button>
        </div>
      </div>
    );
  }

  return null;
}
