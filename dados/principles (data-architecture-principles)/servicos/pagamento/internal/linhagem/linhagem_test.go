package linhagem

import (
	"context"
	"encoding/json"
	"net/http"
	"net/http/httptest"
	"strings"
	"testing"
	"time"
)

// catalogoFalso uses the table name as its id.
func catalogoFalso(t *testing.T, arestas map[string]bool) *httptest.Server {
	servidor := httptest.NewServer(http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
		if r.Header.Get("Authorization") != "Bearer token" {
			w.WriteHeader(http.StatusUnauthorized)
			return
		}
		if nome, consulta := strings.CutPrefix(r.URL.Path, "/api/v1/tables/name/ordenha.ordenha."); consulta {
			_ = json.NewEncoder(w).Encode(map[string]string{"id": nome})
			return
		}
		var corpo struct {
			Edge struct{ FromEntity, ToEntity referencia } `json:"edge"`
		}
		_ = json.NewDecoder(r.Body).Decode(&corpo)
		arestas[corpo.Edge.FromEntity.ID+">"+corpo.Edge.ToEntity.ID] = true
	}))
	t.Cleanup(servidor.Close)
	return servidor
}

type pendencias struct{ marcadas int }

func (p *pendencias) HaFechamentoSemLinhagem(context.Context) (bool, error) {
	return p.marcadas == 0, nil
}
func (p *pendencias) MarcarLinhagem(context.Context, time.Time) error { p.marcadas++; return nil }

// T15
func TestPagamentoLigadoAosModelosEATabelaDePreco(t *testing.T) {
	arestas := map[string]bool{}
	catalogo := Catalogo{catalogoFalso(t, arestas).URL + "/api", func() string { return "token" }, http.DefaultClient}
	p := &pendencias{}
	for range 2 {
		if err := catalogo.registrarPendentes(context.Background(), p, time.Now); err != nil {
			t.Fatal(err)
		}
	}
	for _, de := range []string{"analitico.fct_qualidade_mensal", "analitico.fct_volume_mensal", "operacional.tabela_preco"} {
		if !arestas[de+">operacional.pagamento"] {
			t.Errorf("falta %s: %v", de, arestas)
		}
	}
	if p.marcadas != 1 {
		t.Errorf("marcou %d vezes", p.marcadas)
	}
}

func TestSemCatalogoFicaPendente(t *testing.T) {
	recusado := Catalogo{catalogoFalso(t, map[string]bool{}).URL + "/api", func() string { return "vencido" }, http.DefaultClient}
	ausente := Catalogo{"http://127.0.0.1:1", func() string { return "" }, http.DefaultClient}
	p := &pendencias{}
	if err := recusado.registrarPendentes(context.Background(), p, time.Now); err == nil {
		t.Error("ignorou a recusa do catálogo")
	}
	if err := ausente.registrarPendentes(context.Background(), p, time.Now); err != nil {
		t.Errorf("sem token não deve tentar: %v", err)
	}
	if p.marcadas != 0 {
		t.Error("marcou sem registrar")
	}
}
