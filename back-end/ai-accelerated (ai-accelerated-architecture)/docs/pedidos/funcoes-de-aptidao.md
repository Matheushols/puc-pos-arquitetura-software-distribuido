# Pedido: funções de aptidão

**Etapa:** 6, verificação contínua

## Entradas

- ADRs aceitas

## Texto do pedido

> Escreva testes ArchUnit e Spring Modulith que quebrem o build quando estas decisões forem violadas. Um teste por decisão, com o código da ADR na mensagem.

## O que a revisão mudou

A regra da ADR-SOL-05 proibia qualquer BigDecimal nas classes de regra, até variáveis de cálculo. Ficou só para constantes estáticas.
