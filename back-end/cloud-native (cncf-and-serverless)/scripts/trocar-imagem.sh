#!/bin/sh
# The release of a new version is a pull request in the GitOps repository (section 18.3): here, a commit in Gitea.
# Example: scripts/trocar-imagem.sh inscricoes 1.8.0-com-erro
. "$(dirname "$0")/comum.sh"
servico="$1"; versao="$2"
editar_no_gitea "servicos/$servico/values.yaml" \
  "s|^imagem: registro:5000/largada/$servico:.*|imagem: registro:5000/largada/$servico:$versao|" \
  "$servico: imagem $versao"
