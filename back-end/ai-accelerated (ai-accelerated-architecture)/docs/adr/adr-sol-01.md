---
origem: verificado
modelo: qwen2.5-coder:7b (Ollama, local)
pedido: docs/pedidos/adrs.md
revisado-por: [Marina Duarte (arquiteta), Paulo Lima (especialista)]
verificacao: testes ModulosTest e RegrasDeArquiteturaTest
---

# ADR-SOL-01: monólito modular, e não microsserviços

**Status:** aceita.

## Contexto

A cooperativa tem 3.200 assinantes e 3 pessoas de TI. O sistema tem quatro contextos: Adesão, Rateio, Geração, e Compensação e cobrança. O rascunho da IA propôs cinco microsserviços, um por contexto e mais um de notificação.

## Alternativas

- **Microsserviços:** publicação independente por contexto. Exigem rede, observabilidade distribuída, consistência eventual e mais gente para operar.
- **Monólito sem divisão interna:** o mais simples de começar. As fronteiras se perdem com o tempo.
- **Monólito modular com Spring Modulith:** uma aplicação só, com fronteiras entre módulos verificadas no build.

## Decisão

Monólito modular com Spring Modulith. Cada contexto é um módulo, com esquema próprio no PostgreSQL. Um módulo só usa a API pública ou os eventos de outro, e nunca as tabelas dele.

## Consequências

- (+) Uma aplicação para publicar, monitorar e depurar, no tamanho do time de 3 pessoas.
- (+) As fronteiras ficam prontas para separar um módulo no futuro, se fizer sentido.
- (−) Todos os módulos são publicados juntos.
- (−) A disciplina depende dos testes de arquitetura, que quebram o build quando um módulo acessa os dados de outro.
