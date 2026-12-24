package mes

import (
	"testing"
	"time"

	"ordenha/comum/relogio"
)

func TestPrazos(t *testing.T) {
	em := func(texto string) time.Time {
		instante, err := time.ParseInLocation("2006-01-02 15:04", texto, relogio.Fuso)
		if err != nil {
			t.Fatal(err)
		}
		return instante
	}
	if Mes("2027-03").Terminou(em("2027-03-31 23:59")) || !Mes("2027-03").Terminou(em("2027-04-01 00:00")) {
		t.Error("março termina na virada para 1º de abril")
	}
	if !Mes("2027-12").AceitaContestacao(em("2028-01-20 23:59")) || Mes("2027-12").AceitaContestacao(em("2028-01-21 00:00")) {
		t.Error("o prazo vai até o fim do dia 20 do mês seguinte")
	}
}

func TestLer(t *testing.T) {
	for _, texto := range []string{"2027-13", "2027-3", "03-2027", "", "2027-03-01"} {
		if _, err := Ler(texto); err == nil {
			t.Errorf("aceitou %q", texto)
		}
	}
}
