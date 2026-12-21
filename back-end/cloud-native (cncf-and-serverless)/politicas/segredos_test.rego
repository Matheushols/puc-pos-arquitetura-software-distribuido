package main

import rego.v1

test_secret_com_senha_e_barrado if {
	count(deny) == 1 with input as {"kind": "Secret", "metadata": {"name": "banco"}, "stringData": {"password": "123"}}
}

test_secret_vazio_do_knative_passa if {
	count(deny) == 0 with input as {"kind": "Secret", "metadata": {"name": "webhook-certs"}}
}

test_senha_em_texto_no_conteiner_e_barrada if {
	count(deny) == 1 with input as {"kind": "Deployment", "metadata": {"name": "provas"}, "spec": {"template": {"spec": {"containers": [{"env": [{"name": "DB_PASSWORD", "value": "123"}]}]}}}}
}

test_referencia_ao_secret_e_opcao_booleana_passam if {
	count(deny) == 0 with input as {"kind": "Deployment", "metadata": {"name": "x"}, "spec": {"template": {"spec": {"containers": [{"env": [
		{"name": "DB_PASSWORD", "valueFrom": {"secretKeyRef": {"name": "banco", "key": "password"}}},
		{"name": "ENABLE_SECRET_INFORMER", "value": "true"},
	]}]}}}}
}
