import { Link } from "gatsby";

const PaginaNaoEncontrada = () => (
  <main>
    <h1>Página não encontrada</h1>
    <p>
      O endereço não corresponde a nenhuma página desta vitrine.{" "}
      <Link to="/">Voltar ao início</Link>
    </p>
  </main>
);

export default PaginaNaoEncontrada;
