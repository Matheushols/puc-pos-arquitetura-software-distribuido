# Global identifiers have the same name, type and format in every product.
package malha.interoperabilidade

import rego.v1

identificadores := {"plano_id", "competencia"}

nomes_trocados := {
	"plano": "plano_id",
	"id_plano": "plano_id",
	"codigo_plano": "plano_id",
	"mes": "competencia",
	"mes_referencia": "competencia",
	"mes_competencia": "competencia",
}

deny contains msg if {
	some prop in input.schema[_].properties
	prop.name == "competencia"
	not regex.match(`AAAA-MM`, object.get(prop, "description", ""))
	msg := "'competencia' deve seguir o formato global AAAA-MM e dizê-lo na descrição"
}

deny contains msg if {
	some prop in input.schema[_].properties
	prop.name in identificadores
	prop.logicalType != "string"
	msg := sprintf("'%s' deve ser um texto (logicalType: string) em todos os produtos", [prop.name])
}

deny contains msg if {
	some prop in input.schema[_].properties
	certo := nomes_trocados[prop.name]
	msg := sprintf("o campo '%s' deve usar o nome global '%s'", [prop.name, certo])
}
