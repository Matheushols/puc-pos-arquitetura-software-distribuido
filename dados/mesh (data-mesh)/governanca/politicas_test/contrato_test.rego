package malha.contrato_test

import data.malha.contrato
import rego.v1

completo := {
	"description": {"purpose": "Medir a despesa"},
	"team": [{"username": "gerente.contas", "role": "dono"}],
	"slaProperties": [{"property": "frequency", "value": 1, "unit": "d"}],
	"customProperties": [{"property": "classificacao", "value": "interno"}],
	"schema": [{"properties": [{"name": "plano_id", "description": "Código do plano"}]}],
}

test_contrato_completo if count(contrato.deny) == 0 with input as completo

test_sem_dono if {
	some msg in contrato.deny with input as object.union(completo, {"team": [{"username": "ana", "role": "engenheiro"}]})
	contains(msg, "dono")
}

test_sem_equipe if count(contrato.deny) == 1 with input as object.remove(completo, ["team"])

test_sem_slo if count(contrato.deny) == 1 with input as object.remove(completo, ["slaProperties"])

test_sem_classificacao if count(contrato.deny) == 1 with input as object.remove(completo, ["customProperties"])

test_sem_proposito if count(contrato.deny) == 1 with input as object.remove(completo, ["description"])

test_campo_sem_descricao if {
	some msg in contrato.deny with input as object.union(completo, {"schema": [{"properties": [{"name": "valor"}]}]})
	contains(msg, "'valor'")
}
