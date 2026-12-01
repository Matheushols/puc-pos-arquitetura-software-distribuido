import { enderecoDaFlag } from '../ganchos/useRota'
import { classificarEstado, descreverTrafego, formatarNumero } from '../servicos/estado'
import type { Flag } from '../servicos/tipos'
import { Interruptor } from './Interruptor'
import { SeloEstado } from './SeloEstado'

interface LinhaFlagProps {
  chave: string
  flag: Flag
  exposicoes: number
  estaConfirmada: boolean
  aoAlternar: (chave: string, ativa: boolean) => void
}

export function LinhaFlag({ chave, flag, exposicoes, estaConfirmada, aoAlternar }: LinhaFlagProps) {
  return (
    <tr className={estaConfirmada ? 'linha-flag linha-flag--confirmada' : 'linha-flag'}>
      <th scope="row">
        <a className="chave" href={enderecoDaFlag(chave)}>
          {chave}
        </a>
        <span className="descricao">{flag.descricao}</span>
      </th>
      <td>
        <SeloEstado estado={classificarEstado(flag)} />
      </td>
      <td className="numero">{descreverTrafego(flag)}</td>
      <td className="numero">{formatarNumero(exposicoes)}</td>
      <td className="acao">
        <Interruptor
          estaLigado={flag.ativa}
          rotulo={`${flag.ativa ? 'Desligar' : 'Ligar'} ${chave}`}
          aoAlternar={() => aoAlternar(chave, !flag.ativa)}
        />
      </td>
    </tr>
  )
}
