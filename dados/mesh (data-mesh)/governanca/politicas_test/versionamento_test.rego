package malha.versionamento_test

import data.malha.versionamento
import rego.v1

mudanca(exigida, salto, avancou) := {"mudanca": {
	"de": "1.3.0", "para": "1.4.0", "exigida": exigida, "salto": salto, "avancou": avancou,
	"minima": "2.0.0", "incompativeis": ["campo removido: valor_pago"],
}}

test_primeira_publicacao if count(versionamento.deny) == 0 with input as {}

test_sem_mudanca if count(versionamento.deny) == 0 with input as mudanca("nenhuma", "nenhuma", true)

test_campo_opcional_em_versao_menor if count(versionamento.deny) == 0 with input as mudanca("menor", "menor", true)

test_campo_opcional_sem_subir_versao if count(versionamento.deny) == 1 with input as mudanca("menor", "correcao", true)

test_rn09_incompativel_em_versao_menor if {
	some msg in versionamento.deny with input as mudanca("maior", "menor", true)
	startswith(msg, "RN09")
}

test_rn09_incompativel_em_versao_maior if count(versionamento.deny) == 0 with input as mudanca("maior", "maior", true)

test_versao_que_volta if count(versionamento.deny) == 1 with input as mudanca("nenhuma", "menor", false)
