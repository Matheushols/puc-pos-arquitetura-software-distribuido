// Package relogio is the clock of the services.
package relogio

import (
	"fmt"
	"os"
	"strconv"
	"time"
)

// Recife has no daylight saving time, and the images have no time zone files.
var Recife = time.FixedZone("Recife", -3*60*60)

// Relogio returns the current instant.
type Relogio func() time.Time

// DoAmbiente returns the real clock plus RELOGIO_DESLOCAMENTO seconds: the example of the README happens in 2027.
func DoAmbiente() (Relogio, error) {
	texto := os.Getenv("RELOGIO_DESLOCAMENTO")
	if texto == "" {
		texto = "0"
	}
	segundos, err := strconv.ParseInt(texto, 10, 64)
	if err != nil {
		return nil, fmt.Errorf("RELOGIO_DESLOCAMENTO: %w", err)
	}
	return func() time.Time { return time.Now().Add(time.Duration(segundos) * time.Second).In(Recife) }, nil
}
