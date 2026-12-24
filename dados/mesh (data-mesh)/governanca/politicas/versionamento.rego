# Changes are announced by the version (RN09). The platform compares the contracts and fills input.mudanca.
package malha.versionamento

import rego.v1

deny contains msg if {
	not input.mudanca.avancou
	msg := sprintf("a versão %s é anterior à publicada, %s", [input.mudanca.para, input.mudanca.de])
}

deny contains msg if {
	input.mudanca.exigida == "maior"
	input.mudanca.salto != "maior"
	msg := sprintf("RN09: mudança incompatível exige uma versão maior (%s): %s", [input.mudanca.minima, concat("; ", input.mudanca.incompativeis)])
}

peso := {"nenhuma": 0, "correcao": 1, "menor": 2, "maior": 3}

deny contains msg if {
	input.mudanca.avancou
	input.mudanca.exigida != "maior"
	peso[input.mudanca.salto] < peso[input.mudanca.exigida]
	msg := sprintf("o contrato mudou: publique ao menos como %s", [input.mudanca.minima])
}
