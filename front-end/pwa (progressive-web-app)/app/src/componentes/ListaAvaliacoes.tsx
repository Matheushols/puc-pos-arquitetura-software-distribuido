import type { Avaliacao } from '../tipos/dominio';
import estilos from './ListaAvaliacoes.module.css';

const FORMATADOR_DATA = new Intl.DateTimeFormat('pt-BR', { dateStyle: 'medium' });
const NOTA_MAXIMA = 5;

function Estrelas({ nota }: { nota: number }) {
  const cheias = Math.round(nota);
  return (
    <span className={estilos.estrelas} role="img" aria-label={`${nota} de ${NOTA_MAXIMA} estrelas`}>
      {'★'.repeat(cheias)}
      <span className={estilos.vazias}>{'★'.repeat(NOTA_MAXIMA - cheias)}</span>
    </span>
  );
}

interface PropriedadesAvaliacoes {
  media: number;
  avaliacoes: Avaliacao[];
}

export function ListaAvaliacoes({ media, avaliacoes }: PropriedadesAvaliacoes) {
  return (
    <section aria-labelledby="titulo-avaliacoes" className={estilos.secao}>
      <div className={estilos.cabecalho}>
        <h2 id="titulo-avaliacoes" className={estilos.titulo}>
          Avaliações
        </h2>
        <Estrelas nota={Number(media.toFixed(1))} />
      </div>
      {avaliacoes.length === 0 ? (
        <p className={estilos.vazio}>Ainda sem avaliações.</p>
      ) : (
        <ul className={estilos.lista}>
          {avaliacoes.map((avaliacao, indice) => (
            <li key={`${avaliacao.autor}-${indice}`} className={estilos.item}>
              <div className={estilos.meta}>
                <Estrelas nota={avaliacao.nota} />
                <span>{avaliacao.autor}</span>
                <time dateTime={avaliacao.data}>{FORMATADOR_DATA.format(new Date(avaliacao.data))}</time>
              </div>
              {/* Reviews come from the API in English; translating them would
                  put words in the reviewer's mouth. */}
              <p lang="en">{avaliacao.comentario}</p>
            </li>
          ))}
        </ul>
      )}
    </section>
  );
}
