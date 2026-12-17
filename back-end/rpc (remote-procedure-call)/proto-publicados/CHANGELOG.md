# Contratos publicados do Rota Viva

Cada arquivo `.binpb` é a imagem Buf (um `FileDescriptorSet`) de uma versão publicada dos contratos. O `buf breaking` compara os `.proto` atuais com a mais recente e falha se houver mudança incompatível no mesmo pacote (seção 9.3).

## 1.1.0 (atual, em `proto/`)

- `Posicao`: campo 9 (`bateria_pct`) removido, com número e nome marcados `reserved`.
- `Posicao`: campo novo `recebida_ms = 10`, preenchido pela Ingestão para a retomada do `AcompanharFrota`.

## 1.0.0 (`rotaviva-1.0.0.binpb`)

- Primeira versão: `Telemetria`, `Cercas`, `Alertas` e `Central`.
