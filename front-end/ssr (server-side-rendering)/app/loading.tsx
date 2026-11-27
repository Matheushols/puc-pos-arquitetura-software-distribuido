import EsqueletoGrade from "@/componentes/esqueletos/EsqueletoGrade";

// Shown by the client router while a route without a prefetched shell is being fetched.
export default function Carregando() {
  return <EsqueletoGrade rotulo="Carregando página" />;
}
