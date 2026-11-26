export type Fuso = 'local' | 'utc';
export type UnidadeDistancia = 'km' | 'mi';

const KM_POR_MILHA = 1.609344;
const SEGUNDO = 1000;
const MINUTO = 60 * SEGUNDO;
const HORA = 60 * MINUTO;
const DIA = 24 * HORA;

const numero = new Intl.NumberFormat('pt-BR', { maximumFractionDigits: 1 });

export function formatarRelativo(instante: number, agora: number = Date.now()): string {
  const decorrido = Math.max(agora - instante, 0);
  if (decorrido < MINUTO) return `há ${Math.floor(decorrido / SEGUNDO)} s`;
  if (decorrido < HORA) return `há ${Math.floor(decorrido / MINUTO)} min`;
  if (decorrido < DIA) return `há ${Math.floor(decorrido / HORA)} h`;
  return `há ${Math.floor(decorrido / DIA)} d`;
}

export function formatarDataHora(instante: number, fuso: Fuso): string {
  const texto = new Intl.DateTimeFormat('pt-BR', {
    dateStyle: 'short',
    timeStyle: 'medium',
    timeZone: fuso === 'utc' ? 'UTC' : undefined,
  }).format(instante);
  return fuso === 'utc' ? `${texto} UTC` : texto;
}

export function formatarHora(instante: number, fuso: Fuso): string {
  return new Intl.DateTimeFormat('pt-BR', {
    timeStyle: 'short',
    timeZone: fuso === 'utc' ? 'UTC' : undefined,
  }).format(instante);
}

export function formatarProfundidade(km: number, unidade: UnidadeDistancia): string {
  const valor = unidade === 'mi' ? km / KM_POR_MILHA : km;
  return `${numero.format(valor)} ${unidade}`;
}

function formatarEixo(valor: number, positivo: string, negativo: string): string {
  return `${Math.abs(valor).toFixed(3)}° ${valor >= 0 ? positivo : negativo}`;
}

export function formatarCoordenadas(latitude: number, longitude: number): string {
  return `${formatarEixo(latitude, 'N', 'S')}, ${formatarEixo(longitude, 'L', 'O')}`;
}

export function formatarContagem(quantidade: number, singular: string, plural: string): string {
  return `${quantidade.toLocaleString('pt-BR')} ${quantidade === 1 ? singular : plural}`;
}
