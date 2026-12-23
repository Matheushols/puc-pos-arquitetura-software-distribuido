#!/bin/sh
# Runs once per start, against the Ollama server: a model already in the volume is only checked, not downloaded.
set -eu
for modelo in "$MODELO_TEXTO" "$MODELO_EMBEDDINGS"; do
  echo "baixando $modelo (licença conferida em docs/licencas.yaml)"
  ollama pull "$modelo"
done
ollama list
