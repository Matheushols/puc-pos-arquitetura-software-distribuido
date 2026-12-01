interface InterruptorProps {
  estaLigado: boolean
  rotulo: string
  aoAlternar: () => void
}

export function Interruptor({ estaLigado, rotulo, aoAlternar }: InterruptorProps) {
  return (
    <button
      type="button"
      role="switch"
      aria-checked={estaLigado}
      aria-label={rotulo}
      className="interruptor"
      onClick={aoAlternar}
    >
      <span className="interruptor__trilho" aria-hidden="true">
        <span className="interruptor__botao" />
      </span>
    </button>
  )
}
