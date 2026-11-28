import { formatarDataComHora } from "../utils/formatarData";
import * as estilos from "./Rodape.module.css";

const Rodape = ({ momentoDoBuild }) => (
  <footer className="campo-escuro">
    <div className={`conteudo ${estilos.rodape}`}>
      {/* The build date is the visible proof that this page is a snapshot frozen in time. */}
      <p className={estilos.build}>
        Página gerada em <time dateTime={momentoDoBuild}>{formatarDataComHora(momentoDoBuild)}</time>. Os números do
        GitHub valem para esse instante e só mudam no próximo build.
      </p>
      <p className={estilos.creditos}>
        Código sob licença MIT. Dados dos repositórios obtidos da <a href="https://docs.github.com/rest">API pública do
        GitHub</a>. Tipografia Sora e Inter, sob SIL Open Font License. Projeto acadêmico.
      </p>
    </div>
  </footer>
);

export default Rodape;
