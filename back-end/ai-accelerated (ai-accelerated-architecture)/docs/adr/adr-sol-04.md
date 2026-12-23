---
origem: ia-revisado
modelo: qwen2.5-coder:7b (Ollama, local)
pedido: docs/pedidos/adrs.md
revisado-por: [Marina Duarte (arquiteta), Paulo Lima (especialista)]
---

# ADR-SOL-04: integração com a distribuidora por arquivo

**Status:** aceita.

## Contexto

As distribuidoras não oferecem API para a geração compartilhada. A lista de rateio e o relatório de compensação passam por um portal, como arquivos. Os envios são mensais.

## Alternativas

- **Robô que opera o portal:** automatiza o envio. Pode violar os termos de uso do portal e quebra a cada mudança de tela.
- **Digitação manual no sistema:** sem integração. Milhares de linhas por mês, com erro certo.
- **Importação e exportação de arquivos:** o operador envia e baixa os arquivos no portal, e o sistema gera e lê os arquivos.

## Decisão

Importação e exportação de arquivos, sem robô de portal. O sistema valida formato, totais e unidades conhecidas antes de gravar, e guarda o hash de cada arquivo.

## Consequências

- (+) Nenhuma dependência das telas do portal.
- (+) Os arquivos servem de prova do que foi enviado e recebido.
- (−) Duas tarefas manuais por mês para o operador: enviar a lista e baixar o relatório.
