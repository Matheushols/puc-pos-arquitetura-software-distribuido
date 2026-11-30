import estilos from './MensagemErro.module.css';

interface PropriedadesMensagemErro {
  titulo: string;
  descricao: string;
  aoTentarDeNovo?: () => void;
}

export function MensagemErro({ titulo, descricao, aoTentarDeNovo }: PropriedadesMensagemErro) {
  return (
    <section className={estilos.mensagem} role="alert">
      <h2 className={estilos.titulo}>{titulo}</h2>
      <p className={estilos.descricao}>{descricao}</p>
      {aoTentarDeNovo && (
        <button type="button" className={estilos.botao} onClick={aoTentarDeNovo}>
          Tentar de novo
        </button>
      )}
    </section>
  );
}
