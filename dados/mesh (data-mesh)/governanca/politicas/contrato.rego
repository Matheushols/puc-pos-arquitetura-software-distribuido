# Every product has an owner, a purpose, an SLO, a classification and described fields (RN08).
package malha.contrato

import rego.v1

classificacoes := {"publico", "interno", "confidencial", "restrito"}

deny contains "RN08: o produto precisa de um dono (team com role: dono)" if not tem_dono

tem_dono if {
	some membro in input.team
	membro.role == "dono"
	trim_space(membro.username) != ""
}

deny contains "RN08: o produto precisa de um SLO de atualização (slaProperties com property: frequency)" if not tem_slo

tem_slo if {
	some sla in input.slaProperties
	sla.property == "frequency"
	sla.value > 0
	sla.unit in {"h", "d", "m"}
}

deny contains msg if {
	not classificacao_valida
	msg := sprintf("o produto precisa de customProperties.classificacao: %s", [concat(", ", sort(classificacoes))])
}

classificacao_valida if {
	some cp in input.customProperties
	cp.property == "classificacao"
	cp.value in classificacoes
}

deny contains "o produto precisa de um propósito (description.purpose)" if {
	trim_space(object.get(input, ["description", "purpose"], "")) == ""
}

deny contains msg if {
	some prop in input.schema[_].properties
	trim_space(object.get(prop, "description", "")) == ""
	msg := sprintf("o campo '%s' precisa de uma descrição", [prop.name])
}
