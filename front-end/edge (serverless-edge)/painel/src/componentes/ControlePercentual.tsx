import { useState, type FormEvent } from 'react'
import { classificarEstado } from '../servicos/estado'
import type { Flag } from '../servicos/tipos'

interface ControlePercentualProps {
  flag: Flag
  aoSalvar: (percentual: number) => void
}

export function ControlePercentual({ flag, aoSalvar }: ControlePercentualProps) {
  const [percentual, setPercentual] = useState(flag.percentual)
  const [padrao, alternativa] = flag.variantes
  const foiAlterado = percentual !== flag.percentual
  // The draw is recomputed from the hash, so moving the split moves people
  // between variants mid-experiment.
  const contaminaExperimento = foiAlterado && classificarEstado(flag) === 'experimento'

  function salvar(evento: FormEvent) {
    evento.preventDefault()
    if (foiAlterado) aoSalvar(percentual)
  }

  return (
    <form className="quadro controle-percentual" onSubmit={salvar}>
      <label htmlFor="percentual" className="controle-percentual__rotulo">
        Tráfego na variante <code>{alternativa}</code>
      </label>
      <div className="controle-percentual__linha">
        <input
          id="percentual"
          type="range"
          min={0}
          max={100}
          step={5}
          value={percentual}
          aria-valuetext={`${percentual}% em ${alternativa}, ${100 - percentual}% em ${padrao}`}
          onChange={(evento) => setPercentual(Number(evento.target.value))}
        />
        <output htmlFor="percentual" className="controle-percentual__divisao">
          <span>
            <code>{padrao}</code> {100 - percentual}%
          </span>
          <span>
            <code>{alternativa}</code> {percentual}%
          </span>
        </output>
      </div>
      {contaminaExperimento && (
        <p className="aviso" role="status">
          Este experimento está em andamento. Mudar o percentual reatribui parte das pessoas a outra variante e
          contamina o resultado já coletado.
        </p>
      )}
      <button type="submit" className="botao-primario" disabled={!foiAlterado}>
        Salvar percentual
      </button>
    </form>
  )
}
