import estilos from "./Rodape.module.css";

export default function Rodape() {
  return (
    <footer className={estilos.rodape}>
      <div className={`container ${estilos.interno}`}>
        <p>
          Dados e imagens: <a href="https://www.artic.edu">Art Institute of Chicago</a>, via API
          pública. Metadados sob CC0.
        </p>
        <p>
          Projeto acadêmico de arquitetura híbrida SSR (Server Side Rendering). Renderizado no
          servidor, navegado no cliente.
        </p>
      </div>
    </footer>
  );
}
