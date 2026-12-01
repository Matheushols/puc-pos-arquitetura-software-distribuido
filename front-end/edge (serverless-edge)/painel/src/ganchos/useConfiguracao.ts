import { useCallback, useEffect, useState } from 'react'
import { alterarFlag, desligarEmEmergencia, ErroApi, lerFlags, lerResultados } from '../servicos/api'
import type { AlteracaoFlag, ConfigFlags, LinhaResultado } from '../servicos/tipos'

export interface MarcaAlteracao {
  chave: string
  /** Changes on every save so the confirmation animation restarts. */
  versao: number
}

export function useConfiguracao(token: string, aoRecusarToken: () => void) {
  const [ambiente, setAmbiente] = useState('')
  const [config, setConfig] = useState<ConfigFlags | null>(null)
  const [resultados, setResultados] = useState<LinhaResultado[]>([])
  const [erro, setErro] = useState<string | null>(null)
  const [ultimaAlteracao, setUltimaAlteracao] = useState<MarcaAlteracao | null>(null)

  const tratarFalha = useCallback(
    (falha: unknown) => {
      if (falha instanceof ErroApi && falha.status === 401) return aoRecusarToken()
      if (falha instanceof ErroApi && falha.configAtual) setConfig(falha.configAtual)
      setErro(falha instanceof Error ? falha.message : 'falha inesperada')
    },
    [aoRecusarToken],
  )

  // Bumping this counter is how callers ask for fresh data.
  const [pedidoRecarga, setPedidoRecarga] = useState(0)
  const recarregar = useCallback(() => setPedidoRecarga((pedido) => pedido + 1), [])

  useEffect(() => {
    let foiDescartado = false
    Promise.all([lerFlags(token), lerResultados(token)])
      .then(([flags, metricas]) => {
        if (foiDescartado) return
        setAmbiente(flags.ambiente)
        setConfig(flags.config)
        setResultados(metricas.resultados)
        setErro(null)
      })
      .catch((falha: unknown) => {
        if (!foiDescartado) tratarFalha(falha)
      })
    return () => {
      foiDescartado = true
    }
  }, [token, tratarFalha, pedidoRecarga])

  const registrarSucesso = useCallback((chave: string, novaConfig: ConfigFlags) => {
    setConfig(novaConfig)
    setUltimaAlteracao({ chave, versao: novaConfig.versao })
    setErro(null)
  }, [])

  const aplicarAlteracao = useCallback(
    async (chave: string, alteracao: AlteracaoFlag) => {
      if (!config) return
      try {
        const resposta = await alterarFlag(token, chave, config.versao, alteracao)
        registrarSucesso(chave, resposta.config)
      } catch (falha) {
        tratarFalha(falha)
      }
    },
    [config, token, registrarSucesso, tratarFalha],
  )

  const desligar = useCallback(
    async (chave: string) => {
      try {
        const resposta = await desligarEmEmergencia(token, chave)
        registrarSucesso(chave, resposta.config)
      } catch (falha) {
        tratarFalha(falha)
      }
    },
    [token, registrarSucesso, tratarFalha],
  )

  return { ambiente, config, resultados, erro, ultimaAlteracao, aplicarAlteracao, desligar, recarregar }
}
