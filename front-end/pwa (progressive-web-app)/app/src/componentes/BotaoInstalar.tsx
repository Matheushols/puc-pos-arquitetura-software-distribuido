import { useInstalacao } from '../hooks/useInstalacao';
import estilos from './BotaoInstalar.module.css';

export function BotaoInstalar() {
  const { deveConvidar, instalar, dispensar } = useInstalacao();
  if (!deveConvidar) return null;

  return (
    <aside className={estilos.convite} aria-label="Instalar o Bazar">
      <p className={estilos.texto}>
        <strong>Instale o Bazar</strong> para abrir em janela própria e navegar mesmo sem conexão.
      </p>
      <div className={estilos.acoes}>
        <button type="button" className={estilos.principal} onClick={instalar}>
          Instalar
        </button>
        <button type="button" className={estilos.secundaria} onClick={dispensar}>
          Agora não
        </button>
      </div>
    </aside>
  );
}
