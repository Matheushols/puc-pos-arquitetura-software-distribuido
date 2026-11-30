import { useSearchParams } from 'react-router';
import { GradeProdutos } from '../componentes/GradeProdutos';
import { MensagemErro } from '../componentes/MensagemErro';
import { Paginacao } from '../componentes/Paginacao';
import { useRecurso } from '../hooks/useRecurso';
import { listarProdutos } from '../servicos/catalogo';
import estilos from './Inicio.module.css';

function lerPagina(valor: string | null): number {
  const numero = Number(valor);
  return Number.isInteger(numero) && numero > 0 ? numero : 1;
}

export function Inicio() {
  const [parametros] = useSearchParams();
  const pagina = lerPagina(parametros.get('pagina'));
  const destaques = useRecurso(`destaques-${pagina}`, (sinal) =>
    listarProdutos({ pagina, ordenacao: 'relevancia' }, sinal),
  );

  return (
    <div className={estilos.inicio}>
      <section aria-labelledby="titulo-destaques" className={estilos.secao}>
        <h1 id="titulo-destaques" className={estilos.titulo}>
          Destaques
        </h1>
        {destaques.situacao === 'erro' ? (
          <MensagemErro
            titulo="Não foi possível carregar os produtos"
            descricao="O catálogo não respondeu. Tente de novo em instantes."
            aoTentarDeNovo={destaques.tentarDeNovo}
          />
        ) : (
          <>
            <GradeProdutos
              rotulo="Destaques"
              produtos={destaques.situacao === 'pronto' ? destaques.dados.produtos : undefined}
            />
            {destaques.situacao === 'pronto' && (
              <Paginacao pagina={pagina} totalPaginas={destaques.dados.totalPaginas} />
            )}
          </>
        )}
      </section>
    </div>
  );
}
