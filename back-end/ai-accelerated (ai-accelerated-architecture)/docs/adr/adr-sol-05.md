---
origem: verificado
modelo: qwen2.5-coder:7b (Ollama, local)
pedido: docs/pedidos/adrs.md
revisado-por: [Marina Duarte (arquiteta), Paulo Lima (especialista)]
verificacao: teste RegrasDeArquiteturaTest e RegrasDoCalculoIT
---

# ADR-SOL-05: tarifas e percentuais como dados por vigência

**Status:** aceita.

## Contexto

A tarifa muda no reajuste anual da distribuidora, e o percentual do Fio B não compensado (RN06) muda a cada ano. Um valor errado cobra a mais de milhares de assinantes. Recalcular um mês antigo precisa usar os valores daquele mês.

## Alternativas

- **Constantes no código:** simples, mas cada reajuste exige uma nova versão do sistema, e o histórico se perde.
- **Arquivo de configuração:** muda sem compilar, mas sem histórico por data nem revisão clara.
- **Tabelas com data de vigência:** cada valor tem a data em que começa a valer.

## Decisão

Tarifas, percentuais de transição e desconto da assinatura são dados versionados por vigência, em tabelas. Mudam por migration de dados revisada, e nunca no código. Se faltar o valor de um mês, o cálculo para e pede o cadastro.

## Consequências

- (+) Uma mudança da lei não altera nenhuma linha de código.
- (+) Um mês antigo pode ser recalculado com os valores da época.
- (−) Um dado errado na migration afeta todos. Mitigação: revisão por duas pessoas, uma delas o especialista.
