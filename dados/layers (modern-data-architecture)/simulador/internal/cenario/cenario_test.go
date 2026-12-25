package cenario

import (
	"encoding/json"
	"strings"
	"testing"
	"time"

	"pedal/simulador/internal/cadastro"
	"pedal/simulador/internal/evento"
)

func carregar(t *testing.T) cadastro.Cadastro {
	t.Helper()
	c, err := cadastro.Ler("../../../transformacao/seeds")
	if err != nil {
		t.Fatal(err)
	}
	if len(c.Estacoes) != 300 || len(c.Bicicletas) != 4000 {
		t.Fatalf("%d estações e %d bicicletas", len(c.Estacoes), len(c.Bicicletas))
	}
	return c
}

func contar(eventos []evento.Evento, sufixo string) (total int) {
	for _, e := range eventos {
		if strings.HasSuffix(e.Topico, sufixo) {
			total++
		}
	}
	return total
}

func semRepetidos(t *testing.T, eventos []evento.Evento) {
	t.Helper()
	vistos := map[string]bool{}
	for _, e := range eventos {
		var campos struct {
			ID string `json:"evento_id"`
		}
		if err := json.Unmarshal(e.Payload, &campos); err != nil || vistos[campos.ID] {
			t.Fatalf("evento repetido ou inválido: %s", e.Payload)
		}
		vistos[campos.ID] = true
	}
}

func TestHistorico(t *testing.T) {
	eventos, err := Historico(carregar(t))
	if err != nil {
		t.Fatal(err)
	}
	semRepetidos(t, eventos)
	if r, d := contar(eventos, "/retirada"), contar(eventos, "/devolucao"); r-d != 412 || contar(eventos, "marco-zero/retirada") != 149 || contar(eventos, "marco-zero/devolucao") != 62 {
		t.Fatalf("%d retiradas e %d devoluções", r, d)
	}
}

func TestManhaTemUmPontoNoMar(t *testing.T) {
	eventos, err := Manha(carregar(t))
	if err != nil {
		t.Fatal(err)
	}
	semRepetidos(t, eventos)
	var anterior evento.Posicao
	var todos, validos float64
	pontos := 0
	for _, e := range eventos {
		if !strings.HasSuffix(e.Topico, "/gps") {
			continue
		}
		var p evento.Posicao
		if err := json.Unmarshal(e.Payload, &p); err != nil {
			t.Fatal(err)
		}
		if pontos > 0 {
			trecho := anterior.Distancia(p)
			todos += trecho
			if trecho < 1 {
				validos += trecho
			} else if pontos == pontoNoMar && !e.Em.Equal(segunda(8, 12, 30)) {
				t.Fatalf("ponto no mar às %s", e.Em)
			}
		}
		anterior = p
		pontos++
	}
	if pontos != 44 || todos < 7.9 || todos > 8.2 || validos < 2.55 || validos > 2.75 {
		t.Fatalf("%d pontos, %.2f km com todos e %.2f km sem o salto", pontos, todos, validos)
	}
}

func TestReenvio(t *testing.T) {
	estacao, err := carregar(t).Estacao("marco-zero")
	if err != nil {
		t.Fatal(err)
	}
	volta := segunda(7, 40, 0)
	antes, tudo, err := Reenvio{Estacao: estacao, Eventos: 3200, Repetidos: 1140, Ate: volta, Falha: 160 * time.Minute}.Montar()
	if err != nil {
		t.Fatal(err)
	}
	semRepetidos(t, tudo)
	if len(antes) != 1140 || len(tudo) != 3200 || !antes[1139].Em.Before(segunda(5, 0, 1)) || !tudo[3199].Em.Equal(volta) {
		t.Fatalf("%d antes (até %s) e %d na volta (até %s)", len(antes), antes[1139].Em, len(tudo), tudo[3199].Em)
	}
	// RN03: more than 6 hours late would wait for the nightly run.
	if volta.Sub(tudo[0].Em) > 6*time.Hour {
		t.Fatalf("primeiro evento às %s", tudo[0].Em)
	}
}
