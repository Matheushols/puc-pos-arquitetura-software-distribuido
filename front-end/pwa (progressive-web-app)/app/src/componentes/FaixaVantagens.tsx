import estilos from './FaixaVantagens.module.css';

/*
 * What the store does differently, said in plain words. Each line matches
 * something the app really does; none of it is marketing filler.
 */
const VANTAGENS = [
  {
    titulo: 'Funciona sem conexão',
    texto: 'O que você já viu continua aqui offline',
    icone: 'M2 8.5a15 15 0 0 1 20 0M5 12a10 10 0 0 1 14 0M8.5 15.5a5 5 0 0 1 7 0M12 19h.01',
  },
  {
    titulo: 'Carrinho guardado',
    texto: 'Seus itens ficam salvos neste aparelho',
    icone: 'M3 4h2l2.4 10.2a1 1 0 0 0 1 .8h8.9a1 1 0 0 0 1-.8L20 8H6.2M9 19h.01M17 19h.01',
  },
  {
    titulo: 'Pagamento seguro',
    texto: 'O cartão é digitado no Stripe, não aqui',
    icone: 'M12 3l7 3v5c0 4.5-3 8.3-7 10-4-1.7-7-5.5-7-10V6l7-3zM9 12l2 2 4-4',
  },
  {
    titulo: 'Instale o app',
    texto: 'Abre em janela própria, sem loja de apps',
    icone: 'M12 4v11M7 10l5 5 5-5M5 20h14',
  },
];

export function FaixaVantagens() {
  return (
    <ul className={estilos.faixa} aria-label="Vantagens do Bazar">
      {VANTAGENS.map((vantagem) => (
        <li key={vantagem.titulo} className={estilos.item}>
          <svg viewBox="0 0 24 24" width="28" height="28" aria-hidden="true" className={estilos.icone}>
            <path
              d={vantagem.icone}
              fill="none"
              stroke="currentColor"
              strokeWidth="1.8"
              strokeLinecap="round"
              strokeLinejoin="round"
            />
          </svg>
          <span>
            <strong className={estilos.titulo}>{vantagem.titulo}</strong>
            <span className={estilos.texto}>{vantagem.texto}</span>
          </span>
        </li>
      ))}
    </ul>
  );
}
