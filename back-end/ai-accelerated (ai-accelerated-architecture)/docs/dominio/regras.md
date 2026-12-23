---
origem: verificado
modelo: qwen2.5-coder:7b (Ollama, local)
pedido: docs/pedidos/resumo-da-lei.md
revisado-por: [Marina Duarte (arquiteta), Paulo Lima (especialista)]
verificacao: sessão de validação com o especialista, 2027-04-07
---

# Regras de negócio e requisitos

> Simplificações didáticas inspiradas na Lei 14.300/2022. Tarifas e percentuais são fictícios.

## Regras de negócio

### RN01: mesma distribuidora

Assinante e usina precisam estar na área da mesma distribuidora.

### RN02: cota

A cota é um percentual da energia injetada por uma usina. A soma das cotas de uma usina não passa de 100%.

### RN03: dimensionamento da cota

A cota é calculada para cobrir até 80% do consumo médio dos últimos 12 meses do assinante, para não sobrar crédito sem uso. O percentual é arredondado para baixo, com duas casas.

### RN04: mudança de rateio

Uma nova lista de rateio vale a partir do ciclo de faturamento seguinte ao envio. O rateio não muda no meio do mês.

### RN05: créditos compensados

Créditos de energia do mês = energia injetada pela usina no mês × cota. A distribuidora compensa os créditos no consumo do assinante. O crédito que sobra fica guardado por até 60 meses.

### RN06: o que o crédito não cobre

Mesmo com crédito, o assinante paga à distribuidora o custo de disponibilidade, que é o valor mínimo da conta. Para usinas conectadas depois de 07/01/2023, uma parcela crescente da componente Fio B da tarifa também deixa de ser compensada: 15% em 2023, 30% em 2024, 45% em 2025, 60% em 2026, 75% em 2027 e 90% em 2028. Usinas conectadas até 07/01/2023 não têm essa transição.

### RN07: valor da assinatura

O assinante paga à cooperativa o valor efetivamente economizado na conta de luz com 15% de desconto. Valor da assinatura = créditos compensados × valor compensado por kWh × 0,85. O arredondamento é para centavos, com meio centavo para cima.

### RN08: cobrança depois da compensação

A cooperativa só cobra depois de importar o relatório de compensação da distribuidora, com o valor real. Assinante sem compensação no mês fica pendente, sem cobrança.

### RN09: saída

O assinante pode sair com aviso de 90 dias. A cota dele é oferecida à lista de espera da usina, por ordem de chegada.

## Requisitos funcionais

### RF01: cadastro de usina

Cadastrar usina com potência e distribuidora.

### RF02: adesão

Receber adesão com os dados da unidade consumidora e o histórico de consumo.

### RF03: cálculo da cota

Calcular a cota de cada assinante, como percentual da geração de uma usina.

### RF04: lista de rateio

Gerar a lista de rateio de cada usina no formato da distribuidora.

### RF05: geração diária das usinas

Receber a geração das usinas. Os inversores enviam uma leitura por usina por dia. Com as duas usinas da cooperativa, são 2 mensagens por dia no total.

### RF06: relatório de compensação

Importar o relatório mensal de compensação da distribuidora.

### RF07: economia e assinatura

Calcular a economia e o valor da assinatura de cada assinante.

### RF08: cobrança e demonstrativo

Emitir a cobrança e o demonstrativo mensal de economia.

### RF09: lista de espera

Manter uma lista de espera por usina.

### RF10: entrada e saída

Tratar a entrada e a saída de assinantes no ciclo seguinte.
