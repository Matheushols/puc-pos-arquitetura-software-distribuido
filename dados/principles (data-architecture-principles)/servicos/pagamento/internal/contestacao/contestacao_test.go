package contestacao

import (
	"testing"
	"time"
)

func TestDiasUteis(t *testing.T) {
	for de, esperado := range map[string]string{
		"2027-04-12": "2027-04-15", // Monday
		"2027-04-15": "2027-04-20", // Thursday: skips the weekend
		"2027-04-17": "2027-04-21", // Saturday
	} {
		inicio, _ := time.Parse(time.DateOnly, de)
		if veio := somarDiasUteis(inicio, diasUteisParaResponder).Format(time.DateOnly); veio != esperado {
			t.Errorf("%s: esperava %s, veio %s", de, esperado, veio)
		}
	}
}
