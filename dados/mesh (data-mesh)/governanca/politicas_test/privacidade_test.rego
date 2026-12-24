package malha.privacidade_test

import data.malha.privacidade
import rego.v1

produto(campos, declara) := {
	"schema": [{"properties": campos}],
	"customProperties": [{"property": "contemDadoSaude", "value": declara}],
}

cid := {"name": "cid"}

pseudonimo := {"name": "beneficiario_pseudonimo", "tags": ["pseudonimizado"]}

test_sem_dado_de_saude if count(privacidade.deny) == 0 with input as produto([{"name": "plano_id"}, {"name": "nome"}], false)

test_pseudonimizado_e_declarado if count(privacidade.deny) == 0 with input as produto([pseudonimo, cid], true)

test_rn05_nao_declarado if {
	mensagens := privacidade.deny with input as produto([pseudonimo, cid], false)
	count(mensagens) == 1
	some msg in mensagens
	startswith(msg, "RN05")
}

test_rn06_identificador_em_claro if {
	mensagens := privacidade.deny with input as produto([{"name": "beneficiario_id"}, pseudonimo, cid], true)
	count(mensagens) == 1
	some msg in mensagens
	startswith(msg, "RN06")
}

# Section 19.5: the two messages of the first version of the product, and nothing about aggregates.
test_exemplo_da_prevencao if {
	mensagens := privacidade.deny with input as produto([{"name": "beneficiario_id"}, cid, {"name": "ultima_consulta"}], false)
	count(mensagens) == 2
}

# The declaration alone is enough: the health field may have a name that the policy does not know.
test_rn06_saude_so_declarada if {
	some msg in privacidade.deny with input as produto([{"name": "cpf"}, pseudonimo, {"name": "condicao"}], true)
	startswith(msg, "RN06")
}

test_rn07_agregado_sem_contagem if {
	mensagens := privacidade.deny with input as produto([{"name": "plano_id"}, cid], true)
	count(mensagens) == 1
	some msg in mensagens
	startswith(msg, "RN07")
}

test_rn07_agregado_com_contagem if {
	count(privacidade.deny) == 0 with input as produto([cid, {"name": "pessoas", "tags": ["contagem-pessoas"]}], true)
}
