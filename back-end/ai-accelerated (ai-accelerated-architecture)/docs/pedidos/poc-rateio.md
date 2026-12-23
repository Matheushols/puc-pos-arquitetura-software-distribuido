# Pedido: código da POC do rateio

**Etapa:** 5, POC

## Entradas

- UC06
- Esquema do banco
- Dados gerados, nunca os reais

## Texto do pedido

> Versão 1: escreva um serviço que calcule os demonstrativos do mês a partir desta regra e deste esquema, um gerador de 40 mil assinantes fictícios e um teste que compare com uma implementação de referência.
> 
> Versão 2: reescreva o cálculo como um único INSERT ... SELECT por usina, com as tarifas por vigência.

## O que a revisão mudou

A primeira versão ia três vezes ao banco por assinante. A segunda arredondava em ponto flutuante, com meio para par, e o teste de referência pegou.
