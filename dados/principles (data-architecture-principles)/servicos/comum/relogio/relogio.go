// Package relogio is the only source of "now" in the services, so that the example can take place in 2027.
package relogio

import (
	"fmt"
	"os"
	"time"
	_ "time/tzdata" // the final image and Windows have no time zone database
)

// Fuso is the time zone that decides the day and the month of every collection.
var Fuso = carregarFuso()

func carregarFuso() *time.Location {
	fuso, err := time.LoadLocation("America/Sao_Paulo")
	if err != nil {
		panic(err)
	}
	return fuso
}

// Relogio tells the current time.
type Relogio func() time.Time

// DoAmbiente returns a clock that starts at RELOGIO_INICIO and keeps running, or the real one when it is empty.
func DoAmbiente() (Relogio, error) {
	valor := os.Getenv("RELOGIO_INICIO")
	if valor == "" {
		return func() time.Time { return time.Now().In(Fuso) }, nil
	}
	inicio, err := time.Parse(time.RFC3339, valor)
	if err != nil {
		return nil, fmt.Errorf("RELOGIO_INICIO: %w", err)
	}
	partida := time.Now()
	return func() time.Time { return inicio.Add(time.Since(partida)).In(Fuso) }, nil
}

// Fixo returns a stopped clock, for tests.
func Fixo(instante time.Time) Relogio {
	return func() time.Time { return instante.In(Fuso) }
}
