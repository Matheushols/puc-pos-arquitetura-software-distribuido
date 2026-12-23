---
origem: ia-revisado
modelo: qwen2.5-coder:7b (Ollama, local)
pedido: docs/pedidos/adrs.md
revisado-por: [Marina Duarte (arquiteta), Paulo Lima (especialista)]
---

# ADR-SOL-03: sem broker de mensagens

**Status:** aceita.

## Contexto

Os módulos precisam avisar uns aos outros: a lista de rateio enviada ativa assinantes e alimenta a compensação, e o fechamento da geração libera a importação do relatório. O volume é baixo: uma leitura por usina por dia e poucos eventos por mês. O sistema é um monólito modular.

## Alternativas

- **Kafka:** retenção e reprocessamento para grandes volumes. Mais um servidor para o time de 3 pessoas operar, sem volume que justifique.
- **RabbitMQ:** mais simples que o Kafka, com o mesmo custo de mais um servidor.
- **Eventos em memória:** sem infraestrutura. Um evento se perde se a aplicação cair no meio.
- **Eventos do Spring Modulith com registro no banco:** sem infraestrutura nova. O evento é gravado na mesma transação e repetido se o ouvinte falhar.

## Decisão

Sem broker de mensagens enquanto o sistema for um monólito modular. Os eventos entre módulos usam o Spring Modulith, com a publicação registrada no PostgreSQL. Entradas externas, como a geração dos inversores, chegam por HTTP.

## Consequências

- (+) Nenhum servidor a mais para instalar, monitorar e atualizar.
- (+) Nenhum evento perdido: o que não foi processado é repetido quando a aplicação volta.
- (−) Sem reprocessamento de eventos antigos por novos consumidores.
- Rever esta decisão se um módulo virar serviço separado, ou se o volume passar de milhares de mensagens por segundo.
