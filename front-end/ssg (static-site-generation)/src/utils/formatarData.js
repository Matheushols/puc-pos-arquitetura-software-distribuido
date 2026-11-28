// The time zone is fixed so the date rendered at build time and the one rendered
// during hydration are identical, whatever the visitor's own time zone is.
const FORMATO_DATA_LONGA = new Intl.DateTimeFormat("pt-BR", {
  day: "numeric",
  month: "long",
  year: "numeric",
  timeZone: "America/Sao_Paulo",
});

export function formatarData(dataIso) {
  return FORMATO_DATA_LONGA.format(new Date(dataIso));
}
