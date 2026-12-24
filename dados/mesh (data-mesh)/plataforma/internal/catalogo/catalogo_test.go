package catalogo

import (
	"testing"
	"time"

	"cuidar/plataforma/internal/contrato"
)

func TestValidadeDoSLO(t *testing.T) {
	publicada := time.Date(2027, 4, 1, 8, 0, 0, 0, time.UTC)
	casos := []struct {
		slas     []contrato.SLA
		esperada time.Time
	}{
		{[]contrato.SLA{{Propriedade: "frequency", Valor: 1, Unidade: "d"}, {Propriedade: "latency", Valor: 6, Unidade: "h"}}, publicada.Add(30 * time.Hour)},
		{[]contrato.SLA{{Propriedade: "frequency", Valor: 1, Unidade: "m"}, {Propriedade: "latency", Valor: 3, Unidade: "d"}}, time.Date(2027, 5, 4, 8, 0, 0, 0, time.UTC)},
	}
	for _, caso := range casos {
		if v := validade(publicada, caso.slas); !v.Equal(caso.esperada) {
			t.Errorf("%+v: %s", caso.slas, v)
		}
	}
}
