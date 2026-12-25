package api

import (
	"context"
	"encoding/json"
	"errors"
	"net/http"
	"net/http/httptest"
	"os"
	"path/filepath"
	"slices"
	"strings"
	"testing"
	"time"

	"gopkg.in/yaml.v3"

	"pedal/servicos/comum/relogio"
	"pedal/servicos/consulta/internal/ouro"
)

var agora = time.Date(2027, 5, 10, 8, 0, 0, 0, relogio.Recife)

type ouroFalso struct {
	erro   error
	ultimo *ouro.Instante
	falhas []ouro.Sinal
	alerta bool
}

func (o *ouroFalso) Previsao(_ context.Context, estacao string) (ouro.Previsao, error) {
	return ouro.Previsao{Estacao: estacao}, o.erro
}
func (o *ouroFalso) Previsoes(_ context.Context, soAlertas bool) ([]ouro.Previsao, error) {
	o.alerta = soAlertas
	return []ouro.Previsao{}, o.erro
}
func (o *ouroFalso) Manutencao(context.Context) ([]ouro.Bicicleta, error) {
	return []ouro.Bicicleta{}, o.erro
}
func (o *ouroFalso) Indicadores(context.Context, string) ([]ouro.Indicador, error) {
	return []ouro.Indicador{}, o.erro
}
func (o *ouroFalso) Sinais(context.Context) ([]ouro.Sinal, error)              { return nil, ouro.ErrNaoCalculada }
func (o *ouroFalso) TestesFalhando(context.Context) ([]ouro.Sinal, error)      { return o.falhas, nil }
func (o *ouroFalso) UltimoRecebimento(context.Context) (*ouro.Instante, error) { return o.ultimo, nil }

func pedir(t *testing.T, a API, caminho string) *httptest.ResponseRecorder {
	t.Helper()
	resposta := httptest.NewRecorder()
	a.Agora = func() time.Time { return agora }
	a.Rotas().ServeHTTP(resposta, httptest.NewRequest(http.MethodGet, caminho, nil))
	return resposta
}

func TestContratoTemAsMesmasRotas(t *testing.T) {
	var contrato struct {
		Paths map[string]map[string]any `yaml:"paths"`
	}
	if err := yaml.Unmarshal(openapi, &contrato); err != nil {
		t.Fatal(err)
	}
	var doContrato, daAPI []string
	for caminho, metodos := range contrato.Paths {
		for metodo := range metodos {
			doContrato = append(doContrato, strings.ToUpper(metodo)+" "+caminho)
		}
	}
	for padrao := range (API{}).tabela() {
		daAPI = append(daAPI, padrao)
	}
	slices.Sort(doContrato)
	slices.Sort(daAPI)
	if !slices.Equal(doContrato, daAPI) {
		t.Fatalf("contrato = %v\nrotas = %v", doContrato, daAPI)
	}
}

func TestErros(t *testing.T) {
	casos := []struct {
		caminho string
		erro    error
		status  int
	}{
		{"/estacoes/xpto/previsao", ouro.ErrNaoEncontrado, http.StatusNotFound},
		{"/previsoes", ouro.ErrNaoCalculada, http.StatusServiceUnavailable},
		{"/previsoes?alerta=talvez", nil, http.StatusBadRequest},
		{"/indicadores/2027-13", nil, http.StatusBadRequest},
		{"/manutencao/bicicletas", errors.New("segredo interno"), http.StatusInternalServerError},
	}
	for _, c := range casos {
		resposta := pedir(t, API{Ouro: &ouroFalso{erro: c.erro}}, c.caminho)
		if resposta.Code != c.status || strings.Contains(resposta.Body.String(), "segredo") {
			t.Errorf("%s = %d %s", c.caminho, resposta.Code, resposta.Body)
		}
	}
}

func TestSoAlertas(t *testing.T) {
	falso := &ouroFalso{}
	if r := pedir(t, API{Ouro: falso}, "/previsoes?alerta=true"); r.Code != http.StatusOK || !falso.alerta {
		t.Fatalf("resposta = %d, alerta = %t", r.Code, falso.alerta)
	}
}

// T13: the alert of freshness does not depend on the transformations.
func TestAtualidade(t *testing.T) {
	ha := func(d time.Duration) *ouro.Instante { return &ouro.Instante{Time: agora.Add(-d)} }
	for nome, c := range map[string]struct {
		ultimo   *ouro.Instante
		situacao string
	}{"em dia": {ha(time.Minute), "ok"}, "parada por 4 minutos": {ha(4 * time.Minute), "alerta"}, "vazio": {nil, "alerta"}} {
		var sinais []ouro.Sinal
		resposta := pedir(t, API{Ouro: &ouroFalso{ultimo: c.ultimo, falhas: []ouro.Sinal{{Sinal: "testes"}}}}, "/observabilidade")
		if err := json.Unmarshal(resposta.Body.Bytes(), &sinais); err != nil {
			t.Fatal(err)
		}
		if len(sinais) != 2 || sinais[0].Situacao != c.situacao {
			t.Errorf("%s: %+v", nome, sinais)
		}
	}
}

func TestDocumentacaoSoServeAPaginaDoDbt(t *testing.T) {
	pasta := t.TempDir()
	for _, nome := range []string{"index.html", "manifest.json", "run_results.json"} {
		if err := os.WriteFile(filepath.Join(pasta, nome), []byte("conteúdo de "+nome), 0o600); err != nil {
			t.Fatal(err)
		}
	}
	for caminho, status := range map[string]int{"/docs/": 200, "/docs/manifest.json": 200, "/docs/run_results.json": 404, "/docs/catalog.json": 404} {
		if resposta := pedir(t, API{Docs: pasta}, caminho); resposta.Code != status {
			t.Errorf("%s = %d", caminho, resposta.Code)
		}
	}
}
