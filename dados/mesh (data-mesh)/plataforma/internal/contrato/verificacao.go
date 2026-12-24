package contrato

import (
	"fmt"
	"math"
)

// Verificacao is a quality rule: a query that returns a number, and the values it may have.
type Verificacao struct {
	Tipo         string    `yaml:"type"`
	Descricao    string    `yaml:"description"`
	Consulta     string    `yaml:"query"`
	Igual        *float64  `yaml:"mustBe"`
	Menor        *float64  `yaml:"mustBeLessThan"`
	MenorOuIgual *float64  `yaml:"mustBeLessOrEqualTo"`
	Maior        *float64  `yaml:"mustBeGreaterThan"`
	MaiorOuIgual *float64  `yaml:"mustBeGreaterOrEqualTo"`
	Entre        []float64 `yaml:"mustBeBetween"`
}

// Faixa is the interval of accepted values. The ends are exclusive when Aberto is set.
type Faixa struct {
	Min, Max             float64
	MinAberto, MaxAberto bool
}

func (v Verificacao) validar() error {
	if v.Tipo != "sql" || v.Descricao == "" || v.Consulta == "" {
		return fmt.Errorf("verificação '%s': precisa de type sql, description e query", v.Descricao)
	}
	operadores := 0
	for _, usado := range []bool{v.Igual != nil, v.Menor != nil, v.MenorOuIgual != nil, v.Maior != nil, v.MaiorOuIgual != nil, v.Entre != nil} {
		if usado {
			operadores++
		}
	}
	if operadores != 1 || (v.Entre != nil && len(v.Entre) != 2) {
		return fmt.Errorf("verificação '%s': precisa de um só operador mustBe...", v.Descricao)
	}
	return nil
}

// Faixa converts the operator into an interval.
func (v Verificacao) Faixa() Faixa {
	f := Faixa{Min: math.Inf(-1), Max: math.Inf(1)}
	switch {
	case v.Igual != nil:
		f.Min, f.Max = *v.Igual, *v.Igual
	case v.Menor != nil:
		f.Max, f.MaxAberto = *v.Menor, true
	case v.MenorOuIgual != nil:
		f.Max = *v.MenorOuIgual
	case v.Maior != nil:
		f.Min, f.MinAberto = *v.Maior, true
	case v.MaiorOuIgual != nil:
		f.Min = *v.MaiorOuIgual
	case len(v.Entre) == 2:
		f.Min, f.Max = v.Entre[0], v.Entre[1]
	}
	return f
}

// Aceita tells whether the value is inside the interval.
func (f Faixa) Aceita(valor float64) bool {
	if valor < f.Min || (f.MinAberto && valor == f.Min) {
		return false
	}
	return valor < f.Max || (!f.MaxAberto && valor == f.Max)
}

// Contem tells whether every value accepted by the other interval is accepted by this one.
func (f Faixa) Contem(outra Faixa) bool {
	min := outra.Min > f.Min || (outra.Min == f.Min && (!f.MinAberto || outra.MinAberto))
	max := outra.Max < f.Max || (outra.Max == f.Max && (!f.MaxAberto || outra.MaxAberto))
	return min && max
}

func (f Faixa) String() string {
	switch {
	case f.Min == f.Max:
		return fmt.Sprintf("= %v", f.Min)
	case math.IsInf(f.Min, -1):
		return map[bool]string{true: "< ", false: "<= "}[f.MaxAberto] + fmt.Sprint(f.Max)
	case math.IsInf(f.Max, 1):
		return map[bool]string{true: "> ", false: ">= "}[f.MinAberto] + fmt.Sprint(f.Min)
	}
	return fmt.Sprintf("entre %v e %v", f.Min, f.Max)
}
