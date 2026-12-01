import { useSyncExternalStore } from 'react'

const PREFIXO_FLAG = '#/flags/'

function assinarHash(aoMudar: () => void) {
  window.addEventListener('hashchange', aoMudar)
  return () => window.removeEventListener('hashchange', aoMudar)
}

function lerHash() {
  return window.location.hash
}

/**
 * Hash routing keeps the panel a plain static bundle: Pages needs no rewrite
 * rule and the back button works.
 */
export function useFlagSelecionada(): string | null {
  const hash = useSyncExternalStore(assinarHash, lerHash)
  return hash.startsWith(PREFIXO_FLAG) ? decodeURIComponent(hash.slice(PREFIXO_FLAG.length)) : null
}

export function enderecoDaFlag(chave: string): string {
  return `${PREFIXO_FLAG}${encodeURIComponent(chave)}`
}
