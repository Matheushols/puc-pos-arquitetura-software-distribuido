// The time zone is fixed so the text rendered at build time and the one rendered
// during hydration are identical, whatever the visitor's own time zone is.
const FUSO_HORARIO = "America/Sao_Paulo";

const FORMATO_DATA_LONGA = new Intl.DateTimeFormat("pt-BR", {
  day: "numeric",
  month: "long",
  year: "numeric",
  timeZone: FUSO_HORARIO,
});

const FORMATO_HORA = new Intl.DateTimeFormat("pt-BR", {
  hour: "2-digit",
  minute: "2-digit",
  timeZone: FUSO_HORARIO,
});

export function formatarData(dataIso) {
  return FORMATO_DATA_LONGA.format(new Date(dataIso));
}

export function formatarDataComHora(dataIso) {
  const data = new Date(dataIso);
  return `${FORMATO_DATA_LONGA.format(data)}, às ${FORMATO_HORA.format(data)}`;
}
