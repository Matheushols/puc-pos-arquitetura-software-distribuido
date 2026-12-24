# Regulação

Domínio que só consome. O relatório trimestral da ANS sai de outro sistema e lê a malha com a credencial deste domínio:

```bash
docker compose run --rm malha-regulacao consumir contas.despesa-assistencial-mensal --para relatorio-ans-trimestral --campos plano_id,competencia,valor_pago
```
