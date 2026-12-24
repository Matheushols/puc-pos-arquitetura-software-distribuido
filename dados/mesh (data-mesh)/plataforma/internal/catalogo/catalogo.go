// Package catalogo builds the catalog of the mesh from the contracts, the publications and the consumers.
package catalogo

import (
	_ "embed"
	"fmt"
	"html/template"
	"io"
	"time"

	"cuidar/plataforma/internal/contrato"
	"cuidar/plataforma/internal/dominio"
	"cuidar/plataforma/internal/registro"
)

//go:embed catalogo.html
var modelo string

var pagina = template.Must(template.New("catalogo").Funcs(template.FuncMap{
	"data": func(t time.Time) string { return t.Format("02/01/2006 15:04") },
	"dia":  func(t time.Time) string { return t.Format("02/01/2006") },
}).Parse(modelo))

// Item is a major version of a product.
type Item struct {
	Contrato     *contrato.Contrato
	Dominio      dominio.Dominio
	Publicacao   registro.Publicacao
	Consumidores []registro.Consumo
	Mudancas     []string
	Validade     time.Time
	EmDia        bool
	// Retirada is when this version may end. Zero when it is the current one.
	Retirada time.Time
}

// Ancora identifies the item in the page.
func (i Item) Ancora() string { return fmt.Sprintf("%s-v%d", i.Contrato.ID, i.Publicacao.Maior) }

type visao struct {
	GeradoEm     time.Time
	Itens        []Item
	Produtos     int
	EmDia        int
	Consumidores int
}

// Montar lists the versions in use of every product.
func Montar(malha *registro.Malha, dominios dominio.Dominios, agora time.Time) ([]Item, error) {
	var itens []Item
	for _, id := range malha.Produtos() {
		dono, err := dominios.DoProduto(id)
		if err != nil {
			return nil, err
		}
		for _, maior := range malha.Maiores(id) {
			versao, _ := malha.Ultima(id, maior)
			c, err := versao.LerContrato()
			if err != nil {
				return nil, fmt.Errorf("%s %s: %w", id, versao.Versao, err)
			}
			publicacao, _ := malha.UltimaPublicacao(id, maior)
			item := Item{Contrato: c, Dominio: dono, Publicacao: publicacao, Mudancas: versao.Mudancas, Validade: validade(publicacao.PublicadaEm, c.SLA)}
			item.EmDia = !agora.After(item.Validade)
			item.Retirada, _ = malha.FimDaConvivencia(id, maior)
			for _, consumo := range malha.Consumidores(id) {
				if consumo.Maior == maior {
					item.Consumidores = append(item.Consumidores, consumo)
				}
			}
			itens = append(itens, item)
		}
	}
	return itens, nil
}

// validade is when the next publication is late: the frequency plus the latency of the SLO.
func validade(publicada time.Time, slas []contrato.SLA) time.Time {
	for _, sla := range slas {
		if sla.Propriedade != "frequency" && sla.Propriedade != "latency" {
			continue
		}
		switch sla.Unidade {
		case "h":
			publicada = publicada.Add(time.Duration(sla.Valor * float64(time.Hour)))
		case "d":
			publicada = publicada.Add(time.Duration(sla.Valor * 24 * float64(time.Hour)))
		case "m":
			publicada = publicada.AddDate(0, int(sla.Valor), 0)
		}
	}
	return publicada
}

// Escrever writes the page.
func Escrever(w io.Writer, malha *registro.Malha, dominios dominio.Dominios, agora time.Time) error {
	itens, err := Montar(malha, dominios, agora)
	if err != nil {
		return err
	}
	v := visao{GeradoEm: agora, Itens: itens, Produtos: len(malha.Produtos()), Consumidores: len(malha.Consumos())}
	for _, item := range itens {
		if item.EmDia {
			v.EmDia++
		}
	}
	return pagina.Execute(w, v)
}
