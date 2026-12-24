// Package mes is the reference month of a payment.
package mes

import (
	"fmt"
	"time"

	"ordenha/comum/relogio"
)

const formato = "2006-01"

// UltimoDiaParaContestar is the day of the following month until which the producer can contest (RN09).
const UltimoDiaParaContestar = 20

// Mes is a month written as AAAA-MM.
type Mes string

// Ler checks the format of a month.
func Ler(texto string) (Mes, error) {
	if _, err := time.Parse(formato, texto); err != nil {
		return "", fmt.Errorf("mês %q: use AAAA-MM", texto)
	}
	return Mes(texto), nil
}

// Inicio is the first instant of the month in São Paulo.
func (m Mes) Inicio() time.Time {
	inicio, _ := time.ParseInLocation(formato, string(m), relogio.Fuso)
	return inicio
}

func (m Mes) fim() time.Time { return m.Inicio().AddDate(0, 1, 0) }

// Terminou says whether the month is over.
func (m Mes) Terminou(agora time.Time) bool { return !agora.Before(m.fim()) }

// AceitaContestacao says whether the producer can still contest the payment of this month.
func (m Mes) AceitaContestacao(agora time.Time) bool {
	return agora.Before(m.fim().AddDate(0, 0, UltimoDiaParaContestar))
}
