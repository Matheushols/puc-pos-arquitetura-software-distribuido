package cidade

import (
	"strings"
	"testing"
	"time"

	"pedal/servicos/comum/relogio"
	"pedal/simulador/internal/cadastro"
	"pedal/simulador/internal/evento"
)

// A whole day must have about the volume of section 2.1 of the README.
func TestVolumeDeUmDia(t *testing.T) {
	c, err := cadastro.Ler("../../../transformacao/seeds")
	if err != nil {
		t.Fatal(err)
	}
	inicio := time.Date(2027, 5, 10, 0, 0, 0, 0, relogio.Recife)
	totais := map[string]int{}
	cidade, err := Nova(c, 4000, 300, inicio, func(e evento.Evento) error {
		totais[e.Topico[strings.LastIndex(e.Topico, "/")+1:]]++
		return nil
	})
	if err != nil {
		t.Fatal(err)
	}
	for fim := inicio.Add(24 * time.Hour); cidade.agenda[0].em.Before(fim); {
		if err := cidade.passo(); err != nil {
			t.Fatal(err)
		}
	}
	t.Log(totais)
	for tipo, faixa := range map[string][2]int{
		"estado": {432_000, 440_000}, "bateria": {430_000, 440_000}, "gps": {500_000, 1_100_000},
		"retirada": {15_000, 19_000}, "devolucao": {14_500, 19_000}, "viagem": {15_000, 19_000}, "defeito": {5, 100},
	} {
		if total := totais[tipo]; total < faixa[0] || total > faixa[1] {
			t.Errorf("%s = %d, fora de %v", tipo, total, faixa)
		}
	}
}
