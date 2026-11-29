import type { Filtro, Janela, Magnitude } from "../api";

const opcoesDeMagnitude: Array<{ valor: Magnitude; rotulo: string }> = [
  { valor: "todos", rotulo: "Todas" },
  { valor: "1.0", rotulo: "1,0 ou mais" },
  { valor: "2.5", rotulo: "2,5 ou mais" },
  { valor: "4.5", rotulo: "4,5 ou mais" },
  { valor: "significativos", rotulo: "Significativos" },
];

const opcoesDeJanela: Array<{ valor: Janela; rotulo: string }> = [
  { valor: "hora", rotulo: "Última hora" },
  { valor: "dia", rotulo: "Últimas 24 horas" },
  { valor: "semana", rotulo: "Últimos 7 dias" },
  { valor: "mes", rotulo: "Últimos 30 dias" },
];

interface Propriedades {
  filtro: Filtro;
  aoMudar: (filtro: Filtro) => void;
}

export function Filtros({ filtro, aoMudar }: Propriedades) {
  return (
    <div className="sismos-filtros">
      <label>
        <span>Magnitude</span>
        <select
          value={filtro.magnitude}
          onChange={(evento) => aoMudar({ ...filtro, magnitude: evento.target.value as Magnitude })}
        >
          {opcoesDeMagnitude.map((opcao) => (
            <option key={opcao.valor} value={opcao.valor}>
              {opcao.rotulo}
            </option>
          ))}
        </select>
      </label>
      <label>
        <span>Período</span>
        <select
          value={filtro.janela}
          onChange={(evento) => aoMudar({ ...filtro, janela: evento.target.value as Janela })}
        >
          {opcoesDeJanela.map((opcao) => (
            <option key={opcao.valor} value={opcao.valor}>
              {opcao.rotulo}
            </option>
          ))}
        </select>
      </label>
    </div>
  );
}
