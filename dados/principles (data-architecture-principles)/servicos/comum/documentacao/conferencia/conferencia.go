// Package conferencia compares the contract of a service with its routes, in tests.
package conferencia

import (
	"net/http"
	"net/http/httptest"
	"slices"
	"strings"
	"testing"

	"github.com/go-chi/chi/v5"
	"gopkg.in/yaml.v3"
)

const (
	pagina   = "/swagger-ui"
	contrato = "/openapi.yaml"
)

// Conferir fails when the contract and the routes of the service differ.
func Conferir(t *testing.T, api http.Handler, openapi []byte) {
	t.Helper()
	var contratado struct {
		Paths map[string]map[string]any `yaml:"paths"`
	}
	if err := yaml.Unmarshal(openapi, &contratado); err != nil {
		t.Fatal(err)
	}
	var documentadas, servidas []string
	for caminho, operacoes := range contratado.Paths {
		for metodo := range operacoes {
			if metodo != "parameters" {
				documentadas = append(documentadas, strings.ToUpper(metodo)+" "+caminho)
			}
		}
	}
	err := chi.Walk(api.(chi.Routes), func(metodo, caminho string, _ http.Handler, _ ...func(http.Handler) http.Handler) error {
		if caminho != contrato && !strings.HasPrefix(caminho, pagina) {
			servidas = append(servidas, metodo+" "+caminho)
		}
		return nil
	})
	if err != nil {
		t.Fatal(err)
	}
	slices.Sort(documentadas)
	slices.Sort(servidas)
	if !slices.Equal(documentadas, servidas) {
		t.Errorf("contrato e rotas diferem:\ncontrato %q\nrotas    %q", documentadas, servidas)
	}
	for caminho, texto := range map[string]string{contrato: "openapi:", pagina + "/": contrato} {
		resposta := httptest.NewRecorder()
		api.ServeHTTP(resposta, httptest.NewRequest(http.MethodGet, caminho, nil))
		if resposta.Code != http.StatusOK || !strings.Contains(resposta.Body.String(), texto) {
			t.Errorf("GET %s respondeu %d", caminho, resposta.Code)
		}
	}
}
