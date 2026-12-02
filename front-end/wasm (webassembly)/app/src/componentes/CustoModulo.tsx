import { CASOS_DE_TESTE, TAMANHOS_DE_TESTE } from '../medicao/executor';
import { formatarMilissegundos } from '../medicao/formato';
import {
  BANDA_REFERENCIA_MBPS,
  calcularOperacoesParaPagar,
  calcularTempoDownloadMs,
  type TamanhoModulo,
} from '../medicao/modulo';
import { buscarResultado, type TabelaResultados } from '../medicao/resultados';
import styles from './CustoModulo.module.css';

const KILOBYTES = new Intl.NumberFormat('pt-BR', { maximumFractionDigits: 1 });
const INTEIRO = new Intl.NumberFormat('pt-BR');

function formatarBytes(bytes: number): string {
  return `${KILOBYTES.format(bytes / 1024)} KB`;
}

interface Propriedades {
  tamanho: TamanhoModulo | null;
  resultados: TabelaResultados;
}

/** The module's weight and how many runs of each operation it takes to earn it back. */
export function CustoModulo({ tamanho, resultados }: Propriedades) {
  if (!tamanho) return <p className={styles.custo}>Medindo o módulo…</p>;

  const downloadMs = calcularTempoDownloadMs(tamanho.gzipBytes);
  const menor = TAMANHOS_DE_TESTE[0]!;

  return (
    <section className={styles.custo} aria-labelledby="titulo-modulo">
      <h2 id="titulo-modulo" className={styles.titulo}>
        Módulo .wasm
      </h2>
      <p className={styles.linha}>
        {formatarBytes(tamanho.brutoBytes)} sem compressão · <strong>{formatarBytes(tamanho.gzipBytes)} com gzip</strong>
        {tamanho.transferidoBytes !== null && ` · ${descreverTransferencia(tamanho)}`}
      </p>
      <p className={styles.linha}>
        A {BANDA_REFERENCIA_MBPS} Mbit/s, baixar o módulo comprimido leva {formatarMilissegundos(downloadMs)}. Com a
        imagem de {menor.rotulo}, o peso se paga em:
      </p>
      <ul className={styles.lista}>
        {CASOS_DE_TESTE.map((caso) => {
          const typescript = buscarResultado(resultados, caso.operacao, menor.rotulo, 'typescript');
          const webassembly = buscarResultado(resultados, caso.operacao, menor.rotulo, 'webassembly');
          let texto = 'rode a bateria';
          if (typescript && webassembly) {
            const vezes = calcularOperacoesParaPagar(downloadMs, typescript.medianaMs - webassembly.medianaMs);
            texto = vezes === null ? 'nunca: o WebAssembly não economiza tempo' : `${INTEIRO.format(vezes)} operação(ões)`;
          }
          return (
            <li key={caso.operacao}>
              {caso.rotulo}: {texto}
            </li>
          );
        })}
      </ul>
    </section>
  );
}

/** Less than half the compressed size can only be headers: a cache revalidation. */
function descreverTransferencia({ transferidoBytes, gzipBytes }: TamanhoModulo): string {
  if (transferidoBytes === null) return '';
  if (transferidoBytes === 0) return 'veio do cache nesta carga';
  if (transferidoBytes < gzipBytes / 2) return 'revalidado no cache nesta carga (só cabeçalhos)';
  return `${formatarBytes(transferidoBytes)} transferidos nesta carga`;
}
