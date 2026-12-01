import type { EstadoFlag } from '../servicos/estado'

export function SeloEstado({ estado }: { estado: EstadoFlag }) {
  return (
    <span className="selo-estado" data-estado={estado}>
      <span className="selo-estado__ponto" aria-hidden="true" />
      {estado}
    </span>
  )
}
