/** A result without context is not a result: machine and browser go with every table. */
export interface ContextoMaquina {
  navegador: string;
  plataforma: string;
  nucleos: number | null;
  memoriaGb: number | null;
}

interface NavigatorComDicas extends Navigator {
  userAgentData?: { brands: { brand: string; version: string }[]; platform: string };
  deviceMemory?: number;
}

const MARCAS_GENERICAS = /not.?a.?brand|chromium/i;

export function lerContexto(): ContextoMaquina {
  const navegador = navigator as NavigatorComDicas;
  const dados = navegador.userAgentData;
  const marca = dados?.brands.find((item) => !MARCAS_GENERICAS.test(item.brand)) ?? dados?.brands[0];
  return {
    navegador: marca ? `${marca.brand} ${marca.version}` : navigator.userAgent,
    plataforma: dados?.platform || navigator.platform,
    nucleos: navigator.hardwareConcurrency || null,
    // The browser caps and rounds this value on purpose; it is a hint.
    memoriaGb: navegador.deviceMemory ?? null,
  };
}

export function descreverContexto({ navegador, plataforma, nucleos, memoriaGb }: ContextoMaquina): string {
  const partes = [navegador, plataforma];
  if (nucleos) partes.push(`${nucleos} núcleos lógicos`);
  if (memoriaGb) partes.push(`${memoriaGb} GB de memória (aprox.)`);
  return partes.join(' · ');
}
