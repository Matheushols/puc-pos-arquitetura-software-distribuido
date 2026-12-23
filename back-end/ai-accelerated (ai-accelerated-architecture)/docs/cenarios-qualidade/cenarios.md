---
origem: ia-revisado
modelo: qwen2.5-coder:7b (Ollama, local)
pedido: docs/pedidos/cenarios-de-qualidade.md
revisado-por: [Marina Duarte (arquiteta)]
verificacao: medições em docs/adr/adr-sol-02.md
---

# Cenários de atributos de qualidade

No formato de Bass, Clements e Kazman. A IA propôs "rateio em menos de 1 minuto" sem saber o volume. O time trocou por uma medida justificada pelo crescimento previsto.

## Desempenho: fechamento mensal

| Parte | Valor |
|---|---|
| Fonte | Operador |
| Estímulo | Importação do relatório de compensação |
| Artefato | Módulo de Compensação e cobrança |
| Ambiente | 40 mil assinantes, a meta de 3 anos |
| Resposta | Todos os demonstrativos calculados |
| Medida | Menos de 5 minutos |

## Corretude: valor da assinatura

| Parte | Valor |
|---|---|
| Fonte | Mudança de tarifa ou de ano |
| Estímulo | Nova vigência cadastrada |
| Artefato | Tabelas de vigência e cálculo |
| Ambiente | Fechamento mensal |
| Resposta | Demonstrativos com a tarifa e o percentual do mês certo |
| Medida | Zero assinantes cobrados acima da economia real. Teste de referência com 1.000 casos |

## Modificabilidade: regra muda por lei

| Parte | Valor |
|---|---|
| Fonte | Aneel ou nova lei |
| Estímulo | Percentual de transição alterado |
| Artefato | Tabela de transição do Fio B |
| Ambiente | Produção |
| Resposta | Migration de dados revisada |
| Medida | Zero alterações de código |
