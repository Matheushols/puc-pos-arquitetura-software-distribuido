# Changelog da API Hospeda

Versão do **documento** (`info.version`). A versão da **API** (`/v1`) só muda com quebra de compatibilidade.

## 1.4.0

- A resposta 401 do gateway (chave ausente ou inválida) passa a constar em todas as operações protegidas.
- Novo recurso `GET /publico/hoteis/{hotelId}`: vitrine pública, sem chave e sem preço.
- Novo campo `cancelamentoGratisAte` na reserva: último minuto do cancelamento sem multa, no fuso do hotel.

Mudanças compatíveis: publicadas em `/v1`. O teste de compatibilidade (`CompatibilidadeDoContratoTest`) compara
este contrato com `publicadas/hospeda-v1-1.3.0.yaml` e aprova.

## 1.3.0

- Versão publicada e revisada com os parceiros piloto Viaje Minas e Reserva Já.
