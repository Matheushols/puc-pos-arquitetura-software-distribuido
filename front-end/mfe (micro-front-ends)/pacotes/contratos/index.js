/**
 * Names of every event that may cross a slice boundary, following
 * mirante:<domain>:<fact-in-the-past>. Plain JavaScript so any slice, in any
 * framework or build tool, can read it without compiling this package.
 */
export const eventos = Object.freeze({
  localidadeAlterada: "mirante:clima:localidade-alterada",
});

export const nomesDosEventos = Object.freeze(Object.values(eventos));
