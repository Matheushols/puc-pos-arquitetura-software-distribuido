package api

import (
	"context"
	"encoding/json"
	"errors"
	"net/http"
	"net/http/httptest"
	"slices"
	"strings"
	"testing"
	"time"

	"gopkg.in/yaml.v3"

	"cuidar/plataforma/internal/dominio"
	"cuidar/plataforma/internal/politicas"
	"cuidar/plataforma/internal/registro"
	"cuidar/plataforma/internal/relogio"
)

const governanca = "../../../governanca"

func nova(t *testing.T) API {
	t.Helper()
	dominios, err := dominio.Carregar(governanca)
	if err != nil {
		t.Fatal(err)
	}
	return API{Dominios: dominios, Politicas: politicas.Em(governanca), Agora: relogio.NoDia(time.Date(2027, 4, 12, 0, 0, 0, 0, relogio.Fuso)),
		Carregar:   func(context.Context) (*registro.Malha, error) { return &registro.Malha{}, nil },
		Permissoes: func(context.Context) error { return nil }}
}

func pedir(a API, metodo, caminho, corpo string) *httptest.ResponseRecorder {
	resposta := httptest.NewRecorder()
	a.Rotas().ServeHTTP(resposta, httptest.NewRequest(metodo, caminho, strings.NewReader(corpo)))
	return resposta
}

type operacao struct {
	Corpo struct {
		Content map[string]struct {
			Examples map[string]struct{ Value string }
		}
	} `yaml:"requestBody"`
}

func documentadas(t *testing.T) map[string]map[string]operacao {
	t.Helper()
	var documento struct {
		Paths map[string]map[string]operacao
	}
	if err := yaml.Unmarshal(openapi, &documento); err != nil {
		t.Fatal(err)
	}
	return documento.Paths
}

func TestContratoIgualAsRotas(t *testing.T) {
	var contrato, rotas []string
	for caminho, operacoes := range documentadas(t) {
		for metodo := range operacoes {
			contrato = append(contrato, strings.ToUpper(metodo)+" "+caminho)
		}
	}
	for padrao := range nova(t).tabela() {
		rotas = append(rotas, strings.TrimSuffix(padrao, "{$}"))
	}
	slices.Sort(contrato)
	slices.Sort(rotas)
	if !slices.Equal(contrato, rotas) {
		t.Errorf("contrato e rotas diferem:\ncontrato %q\nrotas    %q", contrato, rotas)
	}
	for caminho, texto := range map[string]string{caminhoContrato: "openapi:", paginaSwagger: caminhoContrato} {
		if r := pedir(nova(t), http.MethodGet, caminho, ""); r.Code != http.StatusOK || !strings.Contains(r.Body.String(), texto) {
			t.Errorf("GET %s respondeu %d", caminho, r.Code)
		}
	}
}

func TestExemplosDaValidacao(t *testing.T) {
	exemplos := documentadas(t)["/contratos/validacao"]["post"].Corpo.Content["application/yaml"].Examples
	for nome, violacoes := range map[string]int{"semPseudonimo": 2, "corrigido": 0} {
		r := pedir(nova(t), http.MethodPost, "/contratos/validacao", exemplos[nome].Value)
		var v validacao
		if err := json.Unmarshal(r.Body.Bytes(), &v); err != nil || r.Code != http.StatusOK || len(v.Violacoes) != violacoes || v.Valido != (violacoes == 0) {
			t.Errorf("%s: %d %s", nome, r.Code, r.Body)
		}
	}
}

func TestPedidosErrados(t *testing.T) {
	casos := []struct {
		metodo, caminho, corpo string
		status                 int
	}{
		{"GET", "/produtos/contas.nada", "", 404},
		{"GET", "/produtos?dominio=nada", "", 404},
		{"GET", "/produtos/contas.nada/versoes/x/contrato", "", 400},
		{"GET", "/dominios/nada/avisos", "", 404},
		{"POST", "/contratos/validacao", "a: [", 400},
		{"POST", "/contratos/validacao", "", 422},
		{"POST", "/contratos/compatibilidade", "id: contas.x\nversion: 1.0.0", 422},
		{"POST", "/contratos/validacao", strings.Repeat("#", tamanhoMaximo+1), 413},
		{"DELETE", "/produtos", "", 405},
	}
	for _, c := range casos {
		if r := pedir(nova(t), c.metodo, c.caminho, c.corpo); r.Code != c.status {
			t.Errorf("%s %s: %d %s", c.metodo, c.caminho, r.Code, r.Body)
		}
	}
}

func TestListaVaziaEFalhaSemDetalhe(t *testing.T) {
	if r := pedir(nova(t), http.MethodGet, "/produtos", ""); strings.TrimSpace(r.Body.String()) != "[]" {
		t.Errorf("lista vazia: %s", r.Body)
	}
	a := nova(t)
	a.Carregar = func(context.Context) (*registro.Malha, error) { return nil, errors.New("segredo interno") }
	if r := pedir(a, http.MethodGet, "/produtos", ""); r.Code != http.StatusInternalServerError || strings.Contains(r.Body.String(), "segredo") {
		t.Errorf("%d %s", r.Code, r.Body)
	}
}
