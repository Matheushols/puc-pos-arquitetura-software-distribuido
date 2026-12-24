package problema

import (
	"errors"
	"net/http/httptest"
	"strings"
	"testing"
)

func TestErroInesperadoNaoVazaDetalhes(t *testing.T) {
	w := httptest.NewRecorder()
	Responder(w, httptest.NewRequest("GET", "/x", nil), errors.New("senha do banco errada"))
	if w.Code != 500 || strings.Contains(w.Body.String(), "senha") {
		t.Fatalf("resposta %d %s", w.Code, w.Body)
	}
}

func TestLerRecusaCampoDesconhecidoEConteudoDepoisDoJSON(t *testing.T) {
	for _, corpo := range []string{`{"outro": 1}`, `{"nome": "a"} {}`, `{`, ``} {
		var destino struct{ Nome string }
		if err := Ler(httptest.NewRecorder(), httptest.NewRequest("POST", "/x", strings.NewReader(corpo)), &destino); err == nil {
			t.Errorf("aceitou %q", corpo)
		}
	}
}
