import estilos from './Esqueleto.module.css';

interface Props {
  largura?: string;
  altura?: string;
}

export function Esqueleto({ largura = '100%', altura = '0.875rem' }: Props) {
  return <span className={estilos.esqueleto} style={{ width: largura, height: altura }} aria-hidden="true" />;
}
