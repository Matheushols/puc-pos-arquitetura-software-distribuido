// Package preco turns the quality of the month into the price of the litre. It knows neither HTTP nor the database.
package preco

import (
	"encoding/json"
	"errors"
	"fmt"
	"strings"

	"github.com/shopspring/decimal"
)

// Tabela is a version of the price table, approved by the Financial Manager.
type Tabela struct {
	Versao    string          `json:"-"`
	PrecoBase decimal.Decimal `json:"precoBase"`
	Gordura   PorPasso        `json:"gordura"`
	Proteina  PorPasso        `json:"proteina"`
	CCS       Faixas          `json:"ccs"`
	CBT       Faixas          `json:"cbt"`
}

// PorPasso pays, or discounts, for each whole step away from the reference.
type PorPasso struct {
	Referencia    decimal.Decimal `json:"referencia"`
	Passo         decimal.Decimal `json:"passo"`
	ValorPorPasso decimal.Decimal `json:"valorPorPasso"`
}

// Faixa goes up to Ate, inclusive. The last one has no limit.
type Faixa struct {
	Ate   *int64          `json:"ate"`
	Valor decimal.Decimal `json:"valor"`
}

// Faixas are the bands of a count, from the smallest to the largest.
type Faixas []Faixa

// LerTabela reads the rules as they are stored in tabela_preco.
func LerTabela(versao string, regras []byte) (Tabela, error) {
	tabela := Tabela{Versao: versao}
	if err := json.Unmarshal(regras, &tabela); err != nil {
		return Tabela{}, fmt.Errorf("tabela de preço %s: %w", versao, err)
	}
	if err := errors.Join(tabela.Gordura.validar(), tabela.Proteina.validar(), tabela.CCS.validar(), tabela.CBT.validar()); err != nil {
		return Tabela{}, fmt.Errorf("tabela de preço %s: %w", versao, err)
	}
	return tabela, nil
}

func (p PorPasso) validar() error {
	if !p.Passo.IsPositive() {
		return errors.New("passo deve ser maior que zero")
	}
	return nil
}

func (f Faixas) validar() error {
	for i, faixa := range f {
		ultima := i == len(f)-1
		if len(f) < 2 || ultima != (faixa.Ate == nil) || (i > 0 && !ultima && *faixa.Ate <= *f[i-1].Ate) {
			return errors.New("faixas devem ser crescentes, e só a última sem limite (ao menos duas)")
		}
	}
	if len(f) == 0 {
		return errors.New("faltam faixas")
	}
	return nil
}

func (p PorPasso) avaliar(medida decimal.Decimal) (string, decimal.Decimal) {
	// IntPart drops the fraction towards zero: only whole steps count, above or below.
	passos := medida.Sub(p.Referencia).Div(p.Passo).IntPart()
	valor := p.ValorPorPasso.Mul(decimal.NewFromInt(passos))
	lado := "acima"
	if passos < 0 {
		lado, passos = "abaixo", -passos
	}
	unidade := "décimos inteiros"
	if passos == 1 {
		unidade = "décimo inteiro"
	}
	return fmt.Sprintf("%d %s %s de %s", passos, unidade, lado, virgula(p.Referencia.StringFixed(2))), valor
}

// avaliar rounds the mean to a whole number first, because the bands are whole: 200.4 is 200, and not a gap.
func (f Faixas) avaliar(medida decimal.Decimal) (string, decimal.Decimal) {
	inteiro := medida.Round(0).IntPart()
	for i, faixa := range f {
		if faixa.Ate == nil {
			return fmt.Sprintf("acima de %d", *f[i-1].Ate), faixa.Valor
		}
		if inteiro > *faixa.Ate {
			continue
		}
		if i == 0 {
			return fmt.Sprintf("até %d", *faixa.Ate), faixa.Valor
		}
		return fmt.Sprintf("%d a %d", *f[i-1].Ate+1, *faixa.Ate), faixa.Valor
	}
	panic("faixas sem a última, recusadas em LerTabela")
}

func virgula(numero string) string { return strings.Replace(numero, ".", ",", 1) }
