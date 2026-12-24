package preco

import (
	"errors"

	"github.com/shopspring/decimal"
)

// Precision of the logarithms: far beyond the two places that are kept.
const casasDoLogaritmo = 16

// Medias are the official means of the month (RN06).
type Medias struct {
	Gordura, Proteina, CCS, CBT decimal.Decimal
}

// Analise is a laboratory result.
type Analise struct {
	Gordura, Proteina, CCS, CBT decimal.Decimal
}

// Componente is a line of the calculation record (RN08). The base has no measure.
type Componente struct {
	Nome          string
	ValorMedido   *decimal.Decimal
	Faixa         string
	ValorPorLitro decimal.Decimal
}

// Calculo is the price of the litre and how it was reached.
type Calculo struct {
	PrecoLitro  decimal.Decimal
	Componentes []Componente
}

// Calcular applies the table to the means.
func (t Tabela) Calcular(m Medias) Calculo {
	calculo := Calculo{Componentes: []Componente{{Nome: "BASE", Faixa: "preço base", ValorPorLitro: t.PrecoBase}}}
	somar := func(nome string, medida decimal.Decimal, avaliar func(decimal.Decimal) (string, decimal.Decimal)) {
		faixa, valor := avaliar(medida)
		calculo.Componentes = append(calculo.Componentes, Componente{nome, &medida, faixa, valor})
	}
	somar("GORDURA", m.Gordura, t.Gordura.avaliar)
	somar("PROTEINA", m.Proteina, t.Proteina.avaliar)
	somar("CCS", m.CCS, t.CCS.avaliar)
	somar("CBT", m.CBT, t.CBT.avaliar)
	for _, c := range calculo.Componentes {
		calculo.PrecoLitro = calculo.PrecoLitro.Add(c.ValorPorLitro)
	}
	return calculo
}

// Bruto is the gross payment, in cents.
func (c Calculo) Bruto(litros decimal.Decimal) decimal.Decimal {
	return litros.Mul(c.PrecoLitro).Round(2)
}

// MediasDe calculates the means of a list of analyses. The closing uses the official ones, from dbt. This exists to
// rebuild the record of payments that came from the old spreadsheet.
func MediasDe(analises []Analise) (Medias, error) {
	if len(analises) == 0 {
		return Medias{}, errors.New("sem análises")
	}
	var soma Medias
	for _, a := range analises {
		ccs, errCCS := a.CCS.Ln(casasDoLogaritmo)
		cbt, errCBT := a.CBT.Ln(casasDoLogaritmo)
		if err := errors.Join(errCCS, errCBT); err != nil {
			return Medias{}, err
		}
		soma = Medias{soma.Gordura.Add(a.Gordura), soma.Proteina.Add(a.Proteina), soma.CCS.Add(ccs), soma.CBT.Add(cbt)}
	}
	total := decimal.NewFromInt(int64(len(analises)))
	ccs, errCCS := soma.CCS.Div(total).ExpTaylor(casasDoLogaritmo)
	cbt, errCBT := soma.CBT.Div(total).ExpTaylor(casasDoLogaritmo)
	return Medias{
		Gordura:  soma.Gordura.DivRound(total, 4),
		Proteina: soma.Proteina.DivRound(total, 4),
		CCS:      ccs.Round(2),
		CBT:      cbt.Round(2),
	}, errors.Join(errCCS, errCBT)
}
