# Health data is sensitive personal data (LGPD, art. 11): RN05, RN06 and RN07.
package malha.privacidade

import rego.v1

campos_identificacao := {"beneficiario_id", "cpf", "carteirinha", "nome", "email", "telefone"}

campos_saude := {"cid", "procedimento", "resultado_exame"}

tem_campo_de_saude if {
	some prop in input.schema[_].properties
	prop.name in campos_saude
}

contem_dado_saude_declarado if {
	some cp in input.customProperties
	cp.property == "contemDadoSaude"
	cp.value == true
}

tem_saude if tem_campo_de_saude

tem_saude if contem_dado_saude_declarado

deny contains msg if {
	tem_campo_de_saude
	not contem_dado_saude_declarado
	msg := "RN05: o produto tem dado de saúde, mas não declara contemDadoSaude: true"
}

deny contains msg if {
	tem_saude
	some prop in input.schema[_].properties
	prop.name in campos_identificacao
	not "pseudonimizado" in object.get(prop, "tags", [])
	msg := sprintf("RN06: o campo '%s' identifica uma pessoa num produto com dado de saúde e precisa estar pseudonimizado", [prop.name])
}

# Without anything that points to a person there are no rows of people: the product is an aggregate and must say how many people are in each group.
deny contains msg if {
	tem_saude
	not tem_tag("pseudonimizado")
	not tem_identificacao
	not tem_tag("contagem-pessoas")
	msg := "RN07: produto agregado com dado de saúde precisa de um campo com a tag contagem-pessoas"
}

tem_identificacao if {
	some prop in input.schema[_].properties
	prop.name in campos_identificacao
}

tem_tag(tag) if {
	some prop in input.schema[_].properties
	tag in object.get(prop, "tags", [])
}
