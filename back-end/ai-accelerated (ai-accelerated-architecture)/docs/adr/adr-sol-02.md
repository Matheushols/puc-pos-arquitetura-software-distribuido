---
origem: verificado
modelo: qwen2.5-coder:7b (Ollama, local)
pedido: docs/pedidos/adr-sol-02.md
revisado-por: [Marina Duarte (arquiteta), Paulo Lima (especialista)]
verificacao: POC poc/rateio (seção Medições) e ComparacaoComReferenciaIT
---

# ADR-SOL-02: motor de rateio em SQL, processando em lote

**Status:** aceita.

## Contexto

Todo mês, para cada usina, o sistema calcula créditos, economia e assinatura de cada assinante. Hoje são 3.200 assinantes, e o plano de expansão prevê até 40 mil em 3 anos. A janela entre receber o relatório da distribuidora e emitir as cobranças é de 2 dias. O time de TI tem 3 pessoas. Só ferramentas gratuitas.

## Alternativas

- **Motor de regras comercial:** sugerido pelo rascunho da IA como padrão de mercado e "gratuito para uso inicial". Descartado: a licença é paga, e o uso inicial era um período de avaliação.
- **Drools (Apache 2.0):** poderoso, mas as regras são aritméticas e estáveis, e o time não conhece a ferramenta.
- **Cálculo em Java, assinante por assinante:** simples de entender, mas a POC mostrou o risco de desempenho, com três idas ao banco por assinante.
- **Cálculo em SQL, em lote:** uma consulta por usina, com as tarifas como dados por vigência.

## Decisão

Cálculo em SQL, em lote. Um `INSERT ... SELECT` por usina calcula todos os demonstrativos de uma vez. As regras ficam em funções SQL testadas e em tabelas de vigência.

## Consequências

- (+) 40 mil assinantes em segundos, sem ferramenta nova.
- (+) Regras visíveis e testáveis.
- (−) Parte da regra fica em SQL, e não no domínio Java. Mitigação: um teste compara o SQL com uma implementação de referência em Java em 1.000 casos gerados.
