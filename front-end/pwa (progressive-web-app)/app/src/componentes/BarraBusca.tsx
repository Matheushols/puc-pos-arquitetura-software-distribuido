import { useState, type FormEvent } from 'react';
import { useNavigate, useSearchParams } from 'react-router';
import estilos from './BarraBusca.module.css';

export function BarraBusca() {
  const navegar = useNavigate();
  const [parametros] = useSearchParams();
  const termoNaUrl = parametros.get('q') ?? '';
  const [termo, setTermo] = useState(termoNaUrl);
  const [termoSincronizado, setTermoSincronizado] = useState(termoNaUrl);

  // Keeps the field in step with the URL when the user navigates back and
  // forth between searches, without an effect.
  if (termoNaUrl !== termoSincronizado) {
    setTermoSincronizado(termoNaUrl);
    setTermo(termoNaUrl);
  }

  const enviar = (evento: FormEvent<HTMLFormElement>) => {
    evento.preventDefault();
    const termoLimpo = termo.trim();
    if (!termoLimpo) return;
    navegar(`/busca?q=${encodeURIComponent(termoLimpo)}`);
  };

  return (
    <form role="search" className={estilos.formulario} onSubmit={enviar}>
      <label htmlFor="campo-busca" className="visualmente-oculto">
        Buscar produtos
      </label>
      <input
        id="campo-busca"
        type="search"
        value={termo}
        onChange={(evento) => setTermo(evento.target.value)}
        placeholder="Buscar produtos"
        autoComplete="off"
        enterKeyHint="search"
        className={estilos.campo}
      />
      <button type="submit" className={estilos.botao}>
        Buscar
      </button>
    </form>
  );
}
