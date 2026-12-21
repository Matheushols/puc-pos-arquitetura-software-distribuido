# T20: no secret in plain text reaches the GitOps repository. Secrets are SealedSecrets, sealed with the key of
# the cluster (largada-gitops/plataforma/segredos), and containers read them by reference.
package main

import rego.v1

# The upstream manifests of Knative bring empty Secrets that its webhooks fill in the cluster; those are allowed.
deny contains mensagem if {
	input.kind == "Secret"
	tem_conteudo
	mensagem := sprintf("Secret %s em texto: use um SealedSecret (plataforma/segredos)", [input.metadata.name])
}

deny contains mensagem if {
	some conteiner in conteineres
	some variavel in conteiner.env
	regex.match(`(?i)(^|_)(senha|password|secret|segredo|token|chave)(_|$)`, variavel.name)
	not variavel.value in {"", "true", "false"}
	mensagem := sprintf("%s/%s: a variavel %s tem valor em texto; use secretKeyRef", [input.kind, input.metadata.name, variavel.name])
}

conteineres contains conteiner if {
	some conteiner in input.spec.template.spec.containers
}

conteineres contains conteiner if {
	some conteiner in input.spec.jobTemplate.spec.template.spec.containers
}

tem_conteudo if count(object.get(input, "data", {})) > 0

tem_conteudo if count(object.get(input, "stringData", {})) > 0
