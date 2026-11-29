import { eventos, type LocalidadeAlterada } from "@mirante/contratos";
import { useEffect, useState } from "react";

/**
 * Listens for a place announced by any other slice. Optional by design: with no
 * announcement (Clima removed, slow or broken) this slice keeps its default view.
 */
export function useLocalidadeAnunciada(): LocalidadeAlterada | null {
  const [localidade, setLocalidade] = useState<LocalidadeAlterada | null>(null);

  useEffect(() => {
    function aoAnunciar(evento: CustomEvent<LocalidadeAlterada>) {
      const { nome, latitude, longitude } = evento.detail ?? {};
      if (typeof nome !== "string" || !Number.isFinite(latitude) || !Number.isFinite(longitude)) {
        return;
      }
      setLocalidade({ nome, latitude, longitude });
    }

    window.addEventListener(eventos.localidadeAlterada, aoAnunciar);
    return () => window.removeEventListener(eventos.localidadeAlterada, aoAnunciar);
  }, []);

  return localidade;
}
