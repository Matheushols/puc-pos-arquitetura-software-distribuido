package malha.interoperabilidade_test

import data.malha.interoperabilidade
import rego.v1

com(campo) := {"schema": [{"properties": [campo]}]}

test_competencia_certa if {
	count(interoperabilidade.deny) == 0 with input as com({"name": "competencia", "logicalType": "string", "description": "Mês, no formato AAAA-MM"})
}

test_competencia_sem_formato if {
	count(interoperabilidade.deny) == 1 with input as com({"name": "competencia", "logicalType": "string", "description": "Mês"})
}

test_plano_numerico if count(interoperabilidade.deny) == 1 with input as com({"name": "plano_id", "logicalType": "integer"})

test_nome_trocado if {
	some msg in interoperabilidade.deny with input as com({"name": "codigo_plano", "logicalType": "string"})
	contains(msg, "'plano_id'")
}
