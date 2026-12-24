// Package contrato is the agreement with the laboratory about its result file (P10): columns, order and types.
package contrato

import (
	"fmt"
	"slices"
	"strconv"
	"strings"
	"time"

	"github.com/shopspring/decimal"
)

// Colunas are the expected columns, in order.
var Colunas = []string{"codigo_barras", "analisada_em", "gordura_pct", "proteina_pct", "ccs_mil", "cbt_mil"}

// Analise is a line of the file.
type Analise struct {
	CodigoBarras string
	AnalisadaEm  time.Time
	GorduraPct   decimal.Decimal
	ProteinaPct  decimal.Decimal
	CCSMil       int32
	CBTMil       int32
}

// ConferirCabecalho refuses a file whose columns changed.
func ConferirCabecalho(cabecalho []string) error {
	if !slices.Equal(cabecalho, Colunas) {
		return fmt.Errorf("colunas fora do contrato: esperadas %s; recebidas %s",
			strings.Join(Colunas, ","), strings.Join(cabecalho, ","))
	}
	return nil
}

// Converter turns the fields of a line into an analysis.
func Converter(campos []string) (Analise, error) {
	c := conversor{}
	a := Analise{
		CodigoBarras: c.codigo(campos[0]),
		AnalisadaEm:  c.data(campos[1]),
		GorduraPct:   c.percentual("gordura_pct", campos[2]),
		ProteinaPct:  c.percentual("proteina_pct", campos[3]),
		CCSMil:       c.contagem("ccs_mil", campos[4]),
		CBTMil:       c.contagem("cbt_mil", campos[5]),
	}
	return a, c.err
}

// conversor keeps the first error, so that the conversion reads as a list of fields.
type conversor struct{ err error }

func (c *conversor) recusar(coluna, valor, motivo string) {
	if c.err == nil {
		c.err = fmt.Errorf("%s %q: %s", coluna, valor, motivo)
	}
}

func (c *conversor) codigo(valor string) string {
	if valor == "" || len(valor) > 20 {
		c.recusar("codigo_barras", valor, "deve ter de 1 a 20 caracteres")
	}
	return valor
}

func (c *conversor) data(valor string) time.Time {
	data, err := time.Parse(time.DateOnly, valor)
	if err != nil {
		c.recusar("analisada_em", valor, "deve ser uma data AAAA-MM-DD")
	}
	return data
}

func (c *conversor) percentual(coluna, valor string) decimal.Decimal {
	numero, err := decimal.NewFromString(valor)
	if err != nil || !numero.IsPositive() || numero.GreaterThanOrEqual(decimal.NewFromInt(100)) ||
		!numero.Equal(numero.Truncate(2)) {
		c.recusar(coluna, valor, "deve ser um percentual entre 0 e 100, com ponto e até 2 casas")
	}
	return numero
}

// contagem refuses zero: the geometric mean does not exist with it, and laboratories report a minimum.
func (c *conversor) contagem(coluna, valor string) int32 {
	numero, err := strconv.ParseInt(valor, 10, 32)
	if err != nil || numero < 1 {
		c.recusar(coluna, valor, "deve ser um inteiro maior que zero")
	}
	return int32(numero)
}
