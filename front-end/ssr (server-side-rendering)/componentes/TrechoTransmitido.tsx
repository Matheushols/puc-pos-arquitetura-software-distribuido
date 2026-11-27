import type { ReactNode } from "react";

import estilos from "./TrechoTransmitido.module.css";

/*
 * Root of the content that a page streams after its data arrives. It must be
 * rendered by the async component itself, not around it: with partial
 * prerendering, anything outside the awaited component already belongs to the
 * shell, and the real content arrives as a separate segment.
 * RevelacaoSemScript looks for this marker when JavaScript is off.
 */
export default function TrechoTransmitido({ children }: { children: ReactNode }) {
  return (
    <div data-trecho-transmitido className={estilos.trecho}>
      {children}
    </div>
  );
}
