package armazenamento_test

import (
	"context"
	"net/http"
	"net/http/httptest"
	"os"
	"strings"
	"testing"
	"time"

	"ordenha/coleta-api/internal/armazenamento"
	"ordenha/coleta-api/internal/coleta"
	apihttp "ordenha/coleta-api/internal/http"
	"ordenha/comum/bancoteste"
	"ordenha/comum/relogio"
)

const senha = "senha-do-coletor"

var banco *bancoteste.Banco

func TestMain(m *testing.M) { os.Exit(bancoteste.Executar(m, &banco)) }

func api(t *testing.T) http.Handler {
	agora := relogio.Fixo(time.Date(2027, 4, 12, 8, 0, 0, 0, relogio.Fuso))
	return apihttp.Rotas(coleta.Registro{Repositorio: armazenamento.Repositorio{Pool: banco.Pool(t, "coleta")}, Agora: agora}, senha)
}

func enviar(api http.Handler, senha, corpo string) *httptest.ResponseRecorder {
	pedido := httptest.NewRequest(http.MethodPost, "/coletas", strings.NewReader(corpo))
	pedido.SetBasicAuth("coletor", senha)
	resposta := httptest.NewRecorder()
	api.ServeHTTP(resposta, pedido)
	return resposta
}

func corpo(dia, volume, temperatura, codigo, contraprovaDe string) string {
	return `{"fazendaId": 1042, "tanqueId": 1, "instante": "2027-03-` + dia + `T06:40:00-03:00", "volumeLitros": "` + volume +
		`", "temperaturaC": "` + temperatura + `", "codigoAmostra": "` + codigo + `", "contraprovaDe": "` + contraprovaDe + `"}`
}

func TestColetas(t *testing.T) {
	api := api(t)
	passos := []struct {
		nome, corpo string
		status      int
		contem      string
	}{
		{"T01 volume zero", corpo("05", "0", "4.1", "A-0305", ""), 422, `"campo":"volumeLitros"`},
		{"T02 tanque a 9 °C", corpo("19", "420", "9.0", "A-0319", ""), 201, "Colha a contraprova"},
		{"T05 código repetido", corpo("20", "420", "4.0", "A-0319", ""), 409, "código de barras"},
		{"mesma coleta reenviada", corpo("19", "420", "9.0", "A-0305", ""), 409, "neste instante"},
		{"contraprova", corpo("22", "420", "3.8", "A-0322", "A-0319"), 201, `"avisos":[]`},
		{"segunda contraprova da mesma amostra", corpo("23", "420", "3.8", "A-0305", "A-0319"), 409, "já tem contraprova"},
		{"dia sem amostra", corpo("24", "420", "4.0", "", ""), 201, `"avisos":[]`},
		{"campo desconhecido", `{"volume": 1}`, 400, "unknown field"},
	}
	for _, p := range passos {
		resposta := enviar(api, senha, p.corpo)
		if resposta.Code != p.status || !strings.Contains(resposta.Body.String(), p.contem) {
			t.Errorf("%s: esperava %d com %q, veio %d %s", p.nome, p.status, p.contem, resposta.Code, resposta.Body)
		}
	}
	// A refused sample must not leave its collection behind.
	if total := bancoteste.Valor[int](t, banco, "select count(*)::int from operacional.coleta"); total != 3 {
		t.Errorf("esperava 3 coletas, há %d", total)
	}
}

func TestSemCredencial(t *testing.T) {
	if resposta := enviar(api(t), "errada", corpo("05", "420", "4.1", "A-0305", "")); resposta.Code != 401 {
		t.Fatalf("esperava 401, veio %d", resposta.Code)
	}
}

func TestOrigemImutavel(t *testing.T) {
	pool := banco.Pool(t, "coleta")
	for _, sql := range []string{"update operacional.coleta set temperatura_c = 4", "delete from operacional.amostra"} {
		if _, err := pool.Exec(context.Background(), sql); err == nil || !strings.Contains(err.Error(), "42501") {
			t.Errorf("%s: esperava permissão negada, veio %v", sql, err)
		}
	}
}
