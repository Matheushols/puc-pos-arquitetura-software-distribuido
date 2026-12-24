package contrato

import (
	"fmt"
	"slices"
	"strings"
)

const campoRemovido = "campo removido: "

// Mudanca is a difference between two versions of a contract.
type Mudanca struct {
	Nivel     Nivel
	Descricao string
	// Campo is the changed field. Empty means that the change affects whoever reads the product.
	Campo string
}

// Comparacao is every difference between two versions.
type Comparacao struct {
	De, Para Versao
	Mudancas []Mudanca
}

// Comparar lists what changed for the consumers (section 9.3).
func Comparar(antigo, novo *Contrato) Comparacao {
	c := Comparacao{De: antigo.Versao, Para: novo.Versao}
	c.compararCampos(antigo.Tabela().Campos, novo.Tabela().Campos)
	c.compararQualidade(antigo.Tabela().Qualidade, novo.Tabela().Qualidade)
	if antigo.Tabela().Nome != novo.Tabela().Nome {
		c.anotar(Menor, "", "tabela renomeada: %s", novo.Tabela().Nome)
	}
	if !slices.Equal(antigo.SLA, novo.SLA) {
		c.anotar(Menor, "", "SLO alterado")
	}
	if antigo.Adicional("classificacao") != novo.Adicional("classificacao") {
		c.anotar(Menor, "", "classificação alterada: %s", novo.Adicional("classificacao"))
	}
	if len(c.Mudancas) == 0 && !mesmoConteudo(antigo, novo) {
		c.anotar(Correcao, "", "descrição ou outro texto alterado")
	}
	return c
}

func (c *Comparacao) anotar(nivel Nivel, campo, formato string, argumentos ...any) {
	c.Mudancas = append(c.Mudancas, Mudanca{nivel, fmt.Sprintf(formato, argumentos...), campo})
}

func (c *Comparacao) compararCampos(antigos, novos []Campo) {
	for _, antigo := range antigos {
		i := slices.IndexFunc(novos, func(n Campo) bool { return n.Nome == antigo.Nome })
		if i < 0 {
			c.anotar(Maior, antigo.Nome, campoRemovido+"%s", antigo.Nome)
			continue
		}
		c.compararCampo(antigo, novos[i])
	}
	for _, novo := range novos {
		if slices.ContainsFunc(antigos, func(a Campo) bool { return a.Nome == novo.Nome }) {
			continue
		}
		if novo.Obrigatorio {
			c.anotar(Maior, novo.Nome, "campo novo obrigatório: %s", novo.Nome)
		} else {
			c.anotar(Menor, novo.Nome, "campo novo opcional: %s", novo.Nome)
		}
	}
}

func (c *Comparacao) compararCampo(antigo, novo Campo) {
	nome := antigo.Nome
	if antigo.Tipo != novo.Tipo {
		c.anotar(Maior, nome, "tipo alterado: %s (%s → %s)", nome, antigo.Tipo, novo.Tipo)
	}
	if antigo.Obrigatorio && !novo.Obrigatorio {
		c.anotar(Maior, nome, "campo deixou de ser obrigatório: %s", nome)
	}
	if !antigo.Obrigatorio && novo.Obrigatorio {
		c.anotar(Menor, nome, "campo passou a ser obrigatório: %s", nome)
	}
	if antigo.Chave != novo.Chave {
		c.anotar(Maior, "", "granularidade alterada: %s", nome)
	}
	if antigo.Particionado != novo.Particionado {
		c.anotar(Maior, "", "partição alterada: %s", nome)
	}
	if !slices.Equal(antigo.Tags, novo.Tags) {
		c.anotar(Menor, nome, "marcação alterada: %s", nome)
	}
}

func (c *Comparacao) compararQualidade(antigas, novas []Verificacao) {
	for _, antiga := range antigas {
		i := slices.IndexFunc(novas, func(n Verificacao) bool { return n.Descricao == antiga.Descricao })
		switch {
		case i < 0:
			c.anotar(Maior, "", "verificação de qualidade removida: %s", antiga.Descricao)
		case !antiga.Faixa().Contem(novas[i].Faixa()):
			c.anotar(Maior, "", "qualidade relaxada: %s (%s → %s)", antiga.Descricao, antiga.Faixa(), novas[i].Faixa())
		case semEspacos(antiga.Consulta) != semEspacos(novas[i].Consulta) && !c.citaCampoRemovido(antiga.Consulta):
			// Nobody can tell from the text whether the new query is weaker. A query about a removed field had to change, and
			// the removal is already in the list.
			c.anotar(Maior, "", "consulta de qualidade alterada: %s", antiga.Descricao)
		}
	}
	for _, nova := range novas {
		if !slices.ContainsFunc(antigas, func(a Verificacao) bool { return a.Descricao == nova.Descricao }) {
			c.anotar(Menor, "", "verificação de qualidade nova: %s", nova.Descricao)
		}
	}
}

func semEspacos(consulta string) string { return strings.Join(strings.Fields(consulta), " ") }

func (c *Comparacao) citaCampoRemovido(consulta string) bool {
	return slices.ContainsFunc(c.Mudancas, func(m Mudanca) bool {
		removido, foi := strings.CutPrefix(m.Descricao, campoRemovido)
		return foi && strings.Contains(consulta, removido)
	})
}

// mesmoConteudo ignores the version itself, comments and formatting.
func mesmoConteudo(a, b *Contrato) bool {
	ga, erroA := a.Generico()
	gb, erroB := b.Generico()
	delete(ga, "version")
	delete(gb, "version")
	return erroA == nil && erroB == nil && fmt.Sprint(ga) == fmt.Sprint(gb)
}

// Exigido is the level of the most serious change.
func (c Comparacao) Exigido() Nivel {
	exigido := Nenhum
	for _, m := range c.Mudancas {
		exigido = max(exigido, m.Nivel)
	}
	return exigido
}

// Suficiente tells whether the new version announces the changes.
func (c Comparacao) Suficiente() bool {
	salto, ok := Salto(c.De, c.Para)
	return ok && salto >= c.Exigido()
}

// Incompativeis lists only the changes that need a major version.
func (c Comparacao) Incompativeis() (mudancas []Mudanca) {
	for _, m := range c.Mudancas {
		if m.Nivel == Maior {
			mudancas = append(mudancas, m)
		}
	}
	return mudancas
}

// Afeta tells whether a consumer that reads the given fields notices an incompatible change.
func (c Comparacao) Afeta(campos []string) bool {
	return slices.ContainsFunc(c.Incompativeis(), func(m Mudanca) bool {
		return m.Campo == "" || slices.Contains(campos, m.Campo)
	})
}

// ParaPoliticas is what the versioning policy sees as input.mudanca.
func (c Comparacao) ParaPoliticas() map[string]any {
	descricoes := []any{}
	for _, m := range c.Incompativeis() {
		descricoes = append(descricoes, m.Descricao)
	}
	salto, avancou := Salto(c.De, c.Para)
	return map[string]any{
		"de": c.De.String(), "para": c.Para.String(), "exigida": c.Exigido().String(), "salto": salto.String(),
		"avancou": avancou, "minima": c.De.Minima(c.Exigido()).String(), "incompativeis": descricoes,
	}
}
