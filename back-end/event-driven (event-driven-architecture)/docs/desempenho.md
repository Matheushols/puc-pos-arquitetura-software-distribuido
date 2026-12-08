# Volta com e sem Kafka e Redis: comparação de desempenho

Este documento compara as duas versões do Volta, medidas com a mesma carga, na mesma máquina e no mesmo dia (08/12/2026).

> [!NOTE]
> **Branch do teste:** [`volta-sem-kafka-redis`](https://github.com/Matheushols/puc-pos-arquitetura-software-distribuido/tree/volta-sem-kafka-redis/back-end/event-driven%20%28event-driven-architecture%29). Ela tem a versão sem Kafka e Redis e não deve ser mesclada na `main`, que continua sendo a versão de referência.
>
> **Resultado:**
> - **Mais rápida de ponta a ponta:** sem broker, o cashback chega ao saldo em cerca de metade do tempo (220 a 283 ms contra 489 a 574 ms) e o sistema usa 19% menos memória.
> - **Mais lenta para a loja:** a resposta ao webhook demora de 5 a 7 vezes mais (198 a 256 ms contra 36 a 45 ms).
> - **Menos confiável:** com um serviço fora do ar, os eventos destinados a ele se perdem para sempre.
>
> **Conclusão:** a `main` segue com Kafka e Redis.

| Versão | Branch | Como os eventos viajam | Redis |
|---|---|---|---|
| **A. Kafka + Redis** | `main` | outbox no banco, relay a cada 200 ms, Kafka, consumidores idempotentes, DLQ | filtro de repetidos, cache do saldo, janela do antifraude, ranking, limite por loja |
| **B. HTTP direto, sem broker** | `volta-sem-kafka-redis` | depois do commit, quem publica chama `POST /interno/eventos` de cada assinante e espera a resposta | nenhum: tudo vem do PostgreSQL (ou da memória, no limite por loja) |

O domínio é o mesmo nas duas versões: regras, tabelas, eventos e API pública. Só mudou a forma de entregar os eventos e o que o Redis fazia. Na versão B, os 191 testes passam; são 9 a menos que os 200 da `main`, porque os cenários de Kafka parado, DLQ e Redis pausado deixaram de existir.

## Resumo

| O que se mede (p50) | A. Kafka + Redis | B. HTTP direto | Diferença |
|---|---:|---:|---|
| Resposta ao webhook da loja (compra) | **36 a 45 ms** | 198 a 256 ms | B é **5 a 7 vezes mais lenta** |
| Do webhook até o cashback pendente no saldo | 489 a 574 ms | **220 a 283 ms** | B é **cerca de 2 vezes mais rápida** |
| Da confirmação até o cashback disponível | 471 a 568 ms | **198 a 245 ms** | B é **cerca de 2 vezes mais rápida** |
| Fluxos completos por segundo (compra e confirmação) | 16,7 a 18,7 | **35,8 a 45,6** | B faz **cerca de 2 vezes mais** |
| Leitura do saldo | **17 a 19 ms** | 21 a 24 ms | A é 10 a 30% mais rápida (cache) |
| Memória dos contêineres | 3.791 MiB (10 contêineres) | **3.072 MiB** (8 contêineres) | B usa **19% menos** |
| Compra com a Carteira fora do ar | 202 em 11 ms, cashback chega 8,7 s depois que a Carteira volta | **504 em 5 s e o cashback se perde** | só A é confiável |

Sem broker, o sistema fica mais rápido de ponta a ponta e mais leve, mas a loja passa a esperar a cadeia inteira de reações. Além disso, qualquer serviço fora do ar faz eventos se perderem para sempre.

## Como foi medido

- **Máquina:** AMD Ryzen 7 5700X (8 núcleos, 16 threads), 16 GB de RAM. Docker Desktop 29.3.1 no Windows 11, com todos os contêineres na mesma máquina.
- **Script:** `scripts/desempenho.py`. Usa só a biblioteca padrão do Python e fala apenas com a API de entrada (`localhost:8080`), como um cliente real.
- **Carga:** 300 usuários, um por compra de R$ 100,00, para que nenhuma regra de antifraude dispare. Concorrência de 20 e 3.000 leituras de saldo.
- **Etapas, todas com concorrência 20:**
  1. **Cadastro:** `POST /usuarios`.
  2. **Webhook de compra:** `COMPRA_FEITA` assinado com HMAC; mede-se o tempo até a loja receber o 202.
  3. **Ponta a ponta:** depois do webhook, o script consulta o saldo a cada 20 ms até o pendente ficar positivo. Depois envia `CONFIRMADA` e repete a consulta até o disponível ficar positivo.
  4. **Leitura do saldo:** `GET /usuarios/{id}/saldo`.
- **Aquecimento:** 10 fluxos antes de medir, fora dos números (JIT, pools de conexão).
- **Limites de taxa:** a API de entrada e a Compras subiram com limites altos (`LIMITE_POR_MINUTO` e `LIMITE_WEBHOOKS_POR_MINUTO`). Sem isso, a medição registraria as respostas 429.
- **Rodadas:** duas por versão.
  - **Rodada 1:** volumes novos (`docker compose down -v`).
  - **Rodada 2:** com os dados da primeira. Na versão B, os contêineres já estavam aquecidos; na A, tinham acabado de reiniciar.
- **Resultado:** nenhuma falha nas quatro rodadas. Os números brutos estão em [`desempenho/`](desempenho/).

Para repetir:

```bash
# Versão A (branch main) e, depois, versão B (branch volta-sem-kafka-redis), cada uma com volumes novos
docker compose down -v
LIMITE_POR_MINUTO=1000000 LIMITE_WEBHOOKS_POR_MINUTO=1000000 docker compose up -d --build
python scripts/desempenho.py --rotulo <nome> --compras 300 --concorrencia 20 --leituras 3000
python scripts/resiliencia.py --rotulo <nome>
```

## Resultados completos

Tempos em milissegundos. "R1" e "R2" são as duas rodadas.

### Webhook da loja: tempo até a loja receber a resposta

| | A R1 | A R2 | B R1 | B R2 |
|---|---:|---:|---:|---:|
| Compra, p50 | 36,2 | 44,7 | 255,5 | 197,9 |
| Compra, p95 | 83,1 | 97,2 | 392,0 | 303,8 |
| Compra, p99 | 125,5 | 115,1 | 510,5 | 406,4 |
| Confirmação, p50 | 33,8 | 43,3 | 219,0 | 173,9 |
| Confirmação, p95 | 70,5 | 87,9 | 350,4 | 278,1 |

**Por que B é mais lenta:**
- **Versão A:** a Compras grava a compra e o evento na outbox e responde em seguida.
- **Versão B:** depois do commit, a Compras chama Cashback, Antifraude, Engajamento e Notificações, uma por vez, e espera cada uma. Essas chamadas disparam outras: o Antifraude chama o Cashback, que chama a Carteira, que chama o Engajamento e as Notificações. A loja só recebe o 202 quando essa árvore inteira termina.

### Do webhook ao saldo: tempo até o usuário ver o cashback

| | A R1 | A R2 | B R1 | B R2 |
|---|---:|---:|---:|---:|
| Compra até o pendente, p50 | 489,4 | 574,4 | 283,0 | 220,0 |
| Compra até o pendente, p95 | 886,1 | 935,2 | 425,0 | 329,6 |
| Compra até o pendente, p99 | 1.420,8 | 1.443,1 | 542,9 | 420,6 |
| Confirmação até o disponível, p50 | 471,3 | 567,5 | 245,4 | 198,4 |
| Confirmação até o disponível, p95 | 915,7 | 856,7 | 379,7 | 303,0 |
| Fluxos completos por segundo | 18,7 | 16,7 | 35,8 | 45,6 |

**Aqui B ganha.** Na versão A, o caminho até o saldo passa por três outboxes: Compras, depois Antifraude, depois Cashback, até chegar à Carteira. Cada relay lê sua outbox a cada 200 ms, o que soma em média uns 300 ms de espera, além da ida e volta pelo Kafka. Na B não há fila no meio: quando o webhook responde, o saldo já está atualizado, então o tempo de ponta a ponta é praticamente o tempo do próprio webhook.

Na versão A, a alavanca é o intervalo do relay (`volta.outbox.intervalo-ms`): baixá-lo de 200 para 50 ms deve reduzir boa parte da diferença, em troca de mais consultas à outbox. Essa variação não foi medida aqui.

### Leitura do saldo

| | A R1 | A R2 | B R1 | B R2 |
|---|---:|---:|---:|---:|
| p50 | 16,6 | 19,2 | 24,2 | 20,6 |
| p95 | 30,7 | 32,1 | 39,9 | 34,7 |
| Leituras por segundo | 1.070,5 | 981,9 | 793,5 | 905,0 |

- **A diferença é pequena:** na versão A o saldo vem do cache no Redis; na B, cada leitura soma o extrato no PostgreSQL. Aqui cada usuário tem só 2 ou 3 lançamentos.
- **Por que é pequena:** a maior parte do tempo é a passagem pela API de entrada.
- **Onde cresceria:** com extratos longos, a soma no banco fica mais cara a cada leitura, e o cache passa a valer mais.

### Cadastro

| | A R1 | A R2 | B R1 | B R2 |
|---|---:|---:|---:|---:|
| p50 | 51,5 | 45,5 | 81,7 | 47,9 |
| Cadastros por segundo | 342,5 | 400,7 | 232,9 | 389,1 |

Inconclusivo: na segunda rodada as versões empatam. O cadastro só dispara uma cadeia curta (Engajamento e Notificações), e a primeira rodada da B pegou os serviços recém-criados.

### Memória

| Contêiner | A | B |
|---|---:|---:|
| Seis serviços e a API de entrada | 3.177 MiB | 2.877 MiB |
| PostgreSQL | 189 MiB | 195 MiB |
| Kafka | 420 MiB | não existe |
| Redis | 5 MiB | não existe |
| **Total** | **3.791 MiB** | **3.072 MiB** |

Medido com `docker stats` ao fim da rodada 1. Quase toda a economia vem do Kafka.

## Resiliência: o que se perde sem o broker

Medido com `scripts/resiliencia.py`. O script cadastra um usuário e para o contêiner da Carteira. Com a Carteira fora, envia uma compra de R$ 100,00, sobe a Carteira de novo e espera até 90 s pelo cashback.

| | A. Kafka + Redis | B. HTTP direto |
|---|---|---|
| Resposta à loja com a Carteira fora | 202 em 10,8 ms | **504 em 5.011 ms**: a API de entrada desistiu de esperar a cadeia |
| A compra foi gravada? | sim | sim, mas a loja recebeu um erro |
| Cashback depois que a Carteira voltou | R$ 6,00 pendente, **8,7 s** depois | **R$ 0,00: o evento se perdeu** |

**O que aconteceu na versão B:**
1. O Cashback criou o crédito e chamou a Carteira, que estava fora do ar.
2. A chamada falhou; o log diz `CashbackPendenteCriado ... perdido: http://carteira:8080 indisponível`.
3. A transação do Cashback já tinha sido confirmada, e não existe outbox nem fila para tentar de novo.
4. Se a loja reenviar o webhook por causa do 504, a Compras reconhece o pedido repetido (`"efeito": false`) e não publica nada. Ou seja, nada reconstrói a cadeia.

**Na versão A**, o evento esperou no Kafka até a Carteira voltar e foi aplicado uma vez só.

## O que mais muda além dos números

| | A. Kafka + Redis | B. HTTP direto |
|---|---|---|
| Serviço fora do ar | eventos esperam no tópico | eventos para ele se perdem |
| Erro ao processar um evento | 3 novas tentativas (1 s, 5 s, 30 s) e depois DLQ, com reenvio pelo painel | o erro volta para quem publicou, só no log; nada tenta de novo |
| Ordem dos eventos de um usuário | garantida pela partição (chave = usuário) | depende da ordem das chamadas; travas no banco evitam efeitos errados |
| Lentidão de um serviço | só ele acumula atraso | todos os serviços acima dele na cadeia ficam esperando |
| Threads | um consumidor por partição | cada evento ocupa uma thread de requisição em cada serviço da cadeia (o limite subiu para 400) |
| Um serviço novo passa a ouvir um tópico | assina o tópico, sem mexer em ninguém | entra na lista `volta.assinantes` de todos os serviços que publicam o tópico |
| Infraestrutura | PostgreSQL, Kafka e Redis | só PostgreSQL |
| Limite de webhooks por loja | contado no Redis, vale para todas as instâncias | contado em memória, cada instância conta o seu |

## Conclusão

A versão sem Kafka e Redis é mais simples de operar e usa 19% menos memória. Ela também leva o cashback ao saldo em cerca de metade do tempo e completa o dobro de fluxos por segundo nesta máquina. O preço é pago em três lugares:

1. **A loja:** espera de 5 a 7 vezes mais pela resposta do webhook.
2. **A confiabilidade:** basta um serviço fora do ar para eventos se perderem, como o cashback do teste de resiliência.
3. **O acoplamento:** cada serviço precisa conhecer o endereço de quem o ouve, e a lentidão de um se espalha pela cadeia.

O Redis rende pouco com este volume de dados (de 10 a 30% na leitura do saldo). O Kafka é o que garante que nenhum cashback se perca. O ganho de latência da versão B vem do relay de 200 ms, que pode ser ajustado na versão A sem abrir mão das garantias.
