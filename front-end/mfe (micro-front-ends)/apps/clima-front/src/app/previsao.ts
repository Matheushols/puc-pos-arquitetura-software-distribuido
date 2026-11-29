export interface Localidade {
  nome: string;
  estado: string | null;
  pais: string | null;
  latitude: number;
  longitude: number;
}

export interface Previsao {
  localidade: Localidade;
  atual: {
    temperatura: number;
    sensacaoTermica: number;
    umidade: number;
    ventoKmH: number;
    codigo: number;
    condicao: string;
    ehDia: boolean;
  };
  hoje: {
    maxima: number;
    minima: number;
  };
  medidoEm: string;
}

export type EstadoDaPrevisao =
  | { situacao: 'carregando'; previsao: Previsao | null }
  | { situacao: 'pronto'; previsao: Previsao }
  | { situacao: 'nao-encontrada'; previsao: Previsao | null; cidade: string }
  | { situacao: 'erro'; previsao: Previsao | null };
