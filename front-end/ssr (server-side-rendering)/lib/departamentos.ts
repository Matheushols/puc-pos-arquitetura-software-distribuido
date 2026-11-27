/*
 * Closed list for the filter, identical to the MPA project. A constant in code
 * rather than an API call: it changes too rarely to justify a request.
 */
export const DEPARTAMENTOS = [
  "Prints and Drawings",
  "Photography and Media",
  "Arts of Asia",
  "Textiles",
  "Applied Arts of Europe",
  "Architecture and Design",
  "Arts of the Americas",
  "Painting and Sculpture of Europe",
  "Arts of Greece, Rome, and Byzantium",
  "Contemporary Art",
  "Arts of Africa",
  "Modern Art",
] as const;

export type Departamento = (typeof DEPARTAMENTOS)[number];

export function ehDepartamento(valor: string): valor is Departamento {
  return (DEPARTAMENTOS as readonly string[]).includes(valor);
}
