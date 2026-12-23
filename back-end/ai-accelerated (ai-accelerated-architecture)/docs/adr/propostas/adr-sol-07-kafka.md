---
origem: ia-revisado
modelo: qwen2.5-coder:7b (Ollama, local)
pedido: docs/pedidos/adrs.md
revisado-por: [autor da proposta]
---

# ADR-SOL-07: Kafka para receber a geração dos inversores

**Status:** proposta.

## Contexto

Os inversores das usinas enviam a geração ao sistema. É preciso receber esses dados com segurança e sem perda.

## Alternativas

- **HTTP direto na API:** como é hoje. Se a API estiver fora do ar, o inversor precisa repetir.
- **Kafka:** os inversores publicam num tópico, e o sistema consome.

## Decisão

Usar Kafka como broker de mensagens para receber a geração dos inversores, porque é o padrão de mercado para IoT.

## Consequências

- (+) A geração não se perde se a API estiver fora do ar.
- (−) Mais um servidor para operar.
