import { fileURLToPath } from 'node:url';

const daPasta = relativo => fileURLToPath(new URL(relativo, import.meta.url));

export const RAIZ = daPasta('../..');
export const GATEWAY = daPasta('..');
export const OPERACOES = daPasta('../operacoes');
export const DOCUMENTOS = daPasta('../documentos-permitidos.json');
export const PUBLICADO = daPasta('../esquema-publicado.graphql');
export const GERADO = daPasta('../gerado');
