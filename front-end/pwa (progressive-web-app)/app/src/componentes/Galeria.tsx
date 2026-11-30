import { useState } from 'react';
import estilos from './Galeria.module.css';

interface PropriedadesGaleria {
  imagens: string[];
  titulo: string;
}

export function Galeria({ imagens, titulo }: PropriedadesGaleria) {
  const [indiceAtivo, setIndiceAtivo] = useState(0);
  const imagemAtiva = imagens[indiceAtivo] ?? imagens[0];

  return (
    <div className={estilos.galeria}>
      <div className={estilos.principal}>
        <img
          src={imagemAtiva}
          alt={`${titulo}, imagem ${indiceAtivo + 1} de ${imagens.length}`}
          crossOrigin="anonymous"
          width={600}
          height={600}
          className={estilos.imagem}
        />
      </div>
      {imagens.length > 1 && (
        <ul className={estilos.miniaturas} aria-label="Imagens do produto">
          {imagens.map((imagem, indice) => (
            <li key={imagem}>
              <button
                type="button"
                className={estilos.miniatura}
                aria-pressed={indice === indiceAtivo}
                aria-label={`Ver imagem ${indice + 1}`}
                onClick={() => setIndiceAtivo(indice)}
              >
                <img src={imagem} alt="" crossOrigin="anonymous" loading="lazy" width={72} height={72} />
              </button>
            </li>
          ))}
        </ul>
      )}
    </div>
  );
}
