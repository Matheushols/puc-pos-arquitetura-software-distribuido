import Link from "next/link";

/*
 * Hidden by default; RevelacaoSemScript shows it when JavaScript is off and no
 * streamed segment arrived. That happens when the boundary failed on the
 * server (missing artwork, API down): React then defers the fallback UI to the
 * browser, which cannot render it without scripts.
 */

export default function AvisoSemScript() {
  return (
    <p data-aviso-sem-script hidden>
      Este conteúdo não pôde ser exibido sem JavaScript: a obra pode não existir ou o acervo pode estar
      indisponível. <Link href="/obras">Voltar para as obras</Link>.
    </p>
  );
}
