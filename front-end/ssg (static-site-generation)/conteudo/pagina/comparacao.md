---
titulo: As quatro, lado a lado
colunas:
  - MPA (PHP)
  - SPA (React)
  - Híbrida (Next)
  - Estática (Gatsby)
linhas:
  - criterio: Quando o HTML é produzido
    valores: [na requisição, na navegação, requisição e navegação, no build]
  - criterio: Onde é produzido
    valores: [servidor, cliente, ambos, máquina de build]
  - criterio: Conteúdo no HTML inicial
    valores: [sim, não, sim, sim]
  - criterio: Navegação sem recarga
    valores: [não, sim, sim, sim]
  - criterio: Funciona sem JavaScript
    valores: [sim, não, parcialmente, sim]
  - criterio: Precisa de servidor em produção
    valores: [sim, não, sim, não]
  - criterio: Pode ir para o GitHub Pages
    valores: [não, sim, não, sim]
  - criterio: Dado sempre atualizado
    valores: [sim, sim, sim, "não, até o próximo build"]
  - criterio: Pode consumir API sem CORS
    valores: [sim, não, sim, sim]
---

A geração estática ganha em quase tudo e perde exatamente onde importa decidir: ela troca frescor por velocidade. Para uma vitrine de projetos, é uma troca excelente. Para um painel sísmico, seria inaceitável.
