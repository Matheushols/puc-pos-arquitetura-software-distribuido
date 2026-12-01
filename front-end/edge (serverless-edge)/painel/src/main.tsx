import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import '@fontsource-variable/plus-jakarta-sans/wght.css'
import '@fontsource-variable/jetbrains-mono/wght.css'
import '../../site/estilos/tokens.css'
import './estilos/painel.css'
import { App } from './App'

const raiz = document.getElementById('raiz')
if (!raiz) throw new Error('elemento #raiz ausente em index.html')

createRoot(raiz).render(
  <StrictMode>
    <App />
  </StrictMode>,
)
