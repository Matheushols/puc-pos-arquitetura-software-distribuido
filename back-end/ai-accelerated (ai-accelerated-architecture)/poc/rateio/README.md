# POC do rateio

Código descartável. Ele responde a uma pergunta só: **o cálculo mensal de 40 mil assinantes roda em menos de 5 minutos, em 2 vCPUs e 4 GB?** (seção 11 do README da raiz). Nada daqui é usado pelo `app/`, e nada do `app/` é usado aqui.

```bash
docker compose --profile poc run --build --rm poc-rateio                                          # um INSERT ... SELECT por usina
docker compose --profile poc run --rm -e VERSAO_CALCULO=java-por-assinante poc-rateio             # três idas ao banco por assinante
```

Cada execução recria o esquema, gera os assinantes, mede o cálculo e compara 1.000 resultados com uma conta de referência em Java. O código de saída é 0 quando a hipótese se confirma. As medições estão na [ADR-SOL-02](../../docs/adr/adr-sol-02.md).
