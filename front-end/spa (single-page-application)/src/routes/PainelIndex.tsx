import { useTituloEFoco } from '../hooks/useTituloEFoco';
import estilos from './PainelLateral.module.css';

/** Empty state of the side panel. On narrow screens it is hidden, so focus goes to the list instead. */
export default function PainelIndex() {
  const titulo = useTituloEFoco<HTMLHeadingElement>('Painel', '', 'lista-eventos');

  return (
    <div className={estilos.vazio}>
      <h2 ref={titulo} tabIndex={-1} className={estilos.tituloVazio}>
        Nenhum evento aberto
      </h2>
      <p className={estilos.dica}>
        Escolha um evento na tabela ou clique em um marcador no mapa. O mapa e os filtros continuam
        exatamente como estão: só este painel troca.
      </p>
    </div>
  );
}
