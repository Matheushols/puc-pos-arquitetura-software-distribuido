import { CASOS_DE_TESTE, TAMANHOS_DE_TESTE } from '../medicao/executor';
import { formatarMilissegundos } from '../medicao/formato';
import { buscarResultado, ROTULOS_CAMINHO, type TabelaResultados } from '../medicao/resultados';
import type { Caminho } from '../medicao/tipos';
import styles from './GraficoComparacao.module.css';

interface Propriedades {
  resultados: TabelaResultados;
  caminhos: readonly Caminho[];
}

/**
 * One small chart per operation, each on its own linear scale: grey costs
 * milliseconds and the palette costs seconds, so a shared axis would flatten
 * the cheap operation to nothing. Bars are grouped by image size, one per
 * path, with the value at the tip so identity never rests on colour alone.
 */
export function GraficoComparacao({ resultados, caminhos }: Propriedades) {
  return (
    <figure className={styles.figura}>
      <figcaption className={styles.legenda}>
        <span>Mediana de cinco execuções, em milissegundos. Barra menor é melhor.</span>
        <span className={styles.chaves} aria-hidden="true">
          {caminhos.map((caminho) => (
            <span key={caminho} className={styles.chave}>
              <span className={styles.amostra} data-caminho={caminho} />
              {ROTULOS_CAMINHO[caminho]}
            </span>
          ))}
        </span>
      </figcaption>

      <div className={styles.paineis}>
        {CASOS_DE_TESTE.map((caso) => {
          const valores = TAMANHOS_DE_TESTE.flatMap((tamanho) =>
            caminhos.map((caminho) => buscarResultado(resultados, caso.operacao, tamanho.rotulo, caminho)?.medianaMs ?? 0),
          );
          const maximo = Math.max(...valores, 1);
          return (
            <section key={caso.operacao} className={styles.painel} aria-label={caso.rotulo}>
              <h3 className={styles.titulo}>{caso.rotulo}</h3>
              {TAMANHOS_DE_TESTE.map((tamanho) => (
                <div key={tamanho.rotulo} className={styles.grupo}>
                  <span className={styles.tamanho}>{tamanho.rotulo}</span>
                  <div className={styles.barras}>
                    {caminhos.map((caminho) => {
                      const resultado = buscarResultado(resultados, caso.operacao, tamanho.rotulo, caminho);
                      const descricao = resultado
                        ? `${ROTULOS_CAMINHO[caminho]}: ${formatarMilissegundos(resultado.medianaMs)}`
                        : `${ROTULOS_CAMINHO[caminho]}: ainda não medido`;
                      return (
                        <div key={caminho} className={styles.linha} title={descricao}>
                          <span className="somente-leitor-tela">{descricao}</span>
                          <span
                            className={styles.barra}
                            data-caminho={caminho}
                            // Leaves room for the value label at the tip.
                            style={{ width: resultado ? `calc((100% - 64px) * ${resultado.medianaMs / maximo})` : 0 }}
                            aria-hidden="true"
                          />
                          <span className={styles.valor} aria-hidden="true">
                            {resultado ? formatarMilissegundos(resultado.medianaMs) : ''}
                          </span>
                        </div>
                      );
                    })}
                  </div>
                </div>
              ))}
            </section>
          );
        })}
      </div>
    </figure>
  );
}
