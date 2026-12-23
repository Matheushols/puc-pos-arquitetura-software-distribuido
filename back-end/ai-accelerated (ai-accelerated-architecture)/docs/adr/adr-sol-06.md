---
origem: ia-revisado
modelo: qwen2.5-coder:7b (Ollama, local)
pedido: docs/pedidos/adrs.md
revisado-por: [Marina Duarte (arquiteta), Paulo Lima (especialista)]
---

# ADR-SOL-06: kit de IA local, sem serviço pago

**Status:** aceita.

## Contexto

O time usa IA para rascunhar documentos, buscar decisões e revisar ADRs. Os documentos falam de contratos e de operação da cooperativa. Qualquer pessoa precisa conseguir reproduzir o processo sem pagar nada.

## Alternativas

- **Assistentes comerciais na nuvem:** mais capazes. São pagos, e os documentos saem da empresa.
- **Modelos abertos em servidor alugado com GPU:** mais rápidos, com custo mensal.
- **Ollama no próprio computador, com modelos de licença Apache 2.0:** gratuito e sem dados saindo da máquina. Respostas mais lentas e modelos menos capazes.

## Decisão

Kit local com Ollama e só modelos com licença Apache 2.0 conferida na fonte. O modelo de texto é o qwen2.5-coder:7b, e o de embeddings é o nomic-embed-text. O contêiner do assistente não tem saída para a internet.

## Consequências

- (+) Custo zero de licença.
- (+) Nenhum documento sai da máquina.
- (−) Precisa de 16 GB de RAM no modo completo, ou 8 GB no modo reduzido.
- (−) Um modelo pequeno erra mais: as respostas precisam de citação conferida e de um conjunto de avaliação.
