import { Link } from "gatsby";
import Metadados from "../componentes/Metadados";

const PaginaNaoEncontrada = () => (
  <main className="campo-escuro">
    <div className="conteudo pagina-avulsa">
      <h1>Página não encontrada</h1>
      <p>
        O endereço não corresponde a nenhuma página desta vitrine. <Link to="/">Voltar ao início</Link>
      </p>
    </div>
  </main>
);

export const Head = () => <Metadados titulo="Página não encontrada" />;

export default PaginaNaoEncontrada;
