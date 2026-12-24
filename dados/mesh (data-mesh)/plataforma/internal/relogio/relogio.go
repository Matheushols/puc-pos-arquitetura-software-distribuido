// Package relogio is the only source of "today", so that the example can take place in 2027.
package relogio

import (
	"fmt"
	"os"
	"time"
	_ "time/tzdata" // the final image has no time zone database
)

// Fuso decides the day and the month of every fact.
var Fuso = carregarFuso()

func carregarFuso() *time.Location {
	fuso, err := time.LoadLocation("America/Sao_Paulo")
	if err != nil {
		panic(err)
	}
	return fuso
}

// Instante is a moment of the example. Ordem comes from the real clock: each command is a new process, and two of them
// on the same simulated day must still be ordered.
type Instante struct {
	Em    time.Time
	Ordem int64
}

// Relogio tells the current instant.
type Relogio func() Instante

// DoAmbiente returns a clock on the day of MALHA_HOJE (AAAA-MM-DD), or the real one when it is empty.
func DoAmbiente() (Relogio, error) {
	valor := os.Getenv("MALHA_HOJE")
	if valor == "" {
		return func() Instante { return em(time.Now().In(Fuso)) }, nil
	}
	dia, err := time.ParseInLocation(time.DateOnly, valor, Fuso)
	if err != nil {
		return nil, fmt.Errorf("MALHA_HOJE deve ser AAAA-MM-DD: %w", err)
	}
	return NoDia(dia), nil
}

// NoDia returns a clock with the date of the given day and the real time of day.
func NoDia(dia time.Time) Relogio {
	return func() Instante {
		h, m, s := time.Now().In(Fuso).Clock()
		return em(time.Date(dia.Year(), dia.Month(), dia.Day(), h, m, s, 0, Fuso))
	}
}

func em(t time.Time) Instante {
	return Instante{Em: t, Ordem: time.Now().UnixNano()}
}
