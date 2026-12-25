// Package api serves the gold layer over HTTP, with the OpenAPI contract, Swagger UI and the documentation of dbt.
package api

import (
	"context"
	_ "embed"
	"encoding/json"
	"errors"
	"fmt"
	"log/slog"
	"net/http"
	"os"
	"regexp"
	"strconv"
	"time"

	"github.com/swaggest/swgui/v5emb"

	"pedal/servicos/comum/relogio"
	"pedal/servicos/consulta/internal/ouro"
)

const (
	paginaSwagger   = "/swagger-ui/"
	caminhoContrato = "/openapi.yaml"
	// atrasoMaximo of the last event in the bronze layer. More than this, and the ingestion stopped (section 14.3).
	atrasoMaximo = 3 * time.Minute
	tempoMaximo  = 15 * time.Second
)

// openapi is checked against the routes in the tests.
//
//go:embed openapi.yaml
var openapi []byte

var formatoDoMes = regexp.MustCompile(`^\d{4}-(0[1-9]|1[0-2])$`)

// Leitor is the gold layer.
type Leitor interface {
	Previsao(ctx context.Context, estacao string) (ouro.Previsao, error)
	Previsoes(ctx context.Context, soAlertas bool) ([]ouro.Previsao, error)
	Manutencao(ctx context.Context) ([]ouro.Bicicleta, error)
	Indicadores(ctx context.Context, mes string) ([]ouro.Indicador, error)
	Sinais(ctx context.Context) ([]ouro.Sinal, error)
	TestesFalhando(ctx context.Context) ([]ouro.Sinal, error)
	UltimoRecebimento(ctx context.Context) (*ouro.Instante, error)
}

// API is what the routes need.
type API struct {
	Ouro  Leitor
	Agora relogio.Relogio
	// Docs is the folder where dbt writes its documentation.
	Docs string
}

// erroHTTP is an answer to a wrong request. Any other error is a failure of the service.
type erroHTTP struct {
	status  int
	detalhe string
}

func (e *erroHTTP) Error() string { return e.detalhe }

type tratador func(r *http.Request) (any, error)

func (a API) tabela() map[string]tratador {
	return map[string]tratador{
		"GET /estacoes/{id}/previsao": func(r *http.Request) (any, error) { return a.Ouro.Previsao(r.Context(), r.PathValue("id")) },
		"GET /previsoes":              a.previsoes,
		"GET /manutencao/bicicletas":  func(r *http.Request) (any, error) { return a.Ouro.Manutencao(r.Context()) },
		"GET /indicadores/{mes}":      a.indicadores,
		"GET /observabilidade":        a.observabilidade,
	}
}

// Rotas returns the routes of the service.
func (a API) Rotas() http.Handler {
	rotas := http.NewServeMux()
	for padrao, tratar := range a.tabela() {
		rotas.HandleFunc(padrao, func(w http.ResponseWriter, r *http.Request) {
			ctx, cancelar := context.WithTimeout(r.Context(), tempoMaximo)
			defer cancelar()
			corpo, err := tratar(r.WithContext(ctx))
			if err != nil {
				responderErro(w, r, err)
				return
			}
			w.Header().Set("Content-Type", "application/json; charset=utf-8")
			_ = json.NewEncoder(w).Encode(corpo)
		})
	}
	rotas.HandleFunc("GET /saude", func(w http.ResponseWriter, _ *http.Request) { w.WriteHeader(http.StatusNoContent) })
	rotas.HandleFunc("GET "+caminhoContrato, func(w http.ResponseWriter, _ *http.Request) {
		w.Header().Set("Content-Type", "application/yaml; charset=utf-8")
		_, _ = w.Write(openapi)
	})
	rotas.Handle("GET "+paginaSwagger, v5emb.New("Pedal - Consulta", caminhoContrato, paginaSwagger))
	rotas.Handle("GET /{$}", http.RedirectHandler(paginaSwagger, http.StatusFound))
	a.documentacao(rotas)
	return rotas
}

// documentacao serves only the three files of the static page of dbt, and nothing else from that folder.
func (a API) documentacao(rotas *http.ServeMux) {
	pasta := os.DirFS(a.Docs)
	rotas.Handle("GET /docs", http.RedirectHandler("/docs/", http.StatusMovedPermanently))
	for caminho, arquivo := range map[string]string{"{$}": "index.html", "manifest.json": "manifest.json", "catalog.json": "catalog.json"} {
		rotas.HandleFunc("GET /docs/"+caminho, func(w http.ResponseWriter, r *http.Request) {
			http.ServeFileFS(w, r, pasta, arquivo)
		})
	}
}

func (a API) previsoes(r *http.Request) (any, error) {
	soAlertas := false
	if texto := r.URL.Query().Get("alerta"); texto != "" {
		var err error
		if soAlertas, err = strconv.ParseBool(texto); err != nil {
			return nil, &erroHTTP{http.StatusBadRequest, "alerta precisa ser true ou false"}
		}
	}
	return a.Ouro.Previsoes(r.Context(), soAlertas)
}

func (a API) indicadores(r *http.Request) (any, error) {
	mes := r.PathValue("mes")
	if !formatoDoMes.MatchString(mes) {
		return nil, &erroHTTP{http.StatusBadRequest, "o mês precisa estar no formato 2027-04"}
	}
	return a.Ouro.Indicadores(r.Context(), mes)
}

// observabilidade joins the freshness, measured now, with what the last transformation measured.
func (a API) observabilidade(r *http.Request) (any, error) {
	ultimo, err := a.Ouro.UltimoRecebimento(r.Context())
	if err != nil {
		return nil, err
	}
	falhas, err := a.Ouro.TestesFalhando(r.Context())
	if err != nil && !errors.Is(err, ouro.ErrNaoCalculada) {
		return nil, err
	}
	sinais, err := a.Ouro.Sinais(r.Context())
	if err != nil && !errors.Is(err, ouro.ErrNaoCalculada) {
		return nil, err
	}
	return append(append([]ouro.Sinal{atualidade(ultimo, a.Agora())}, falhas...), sinais...), nil
}

func atualidade(ultimo *ouro.Instante, agora time.Time) ouro.Sinal {
	s := ouro.Sinal{Sinal: "atualidade", Situacao: "ok", Limite: atrasoMaximo.Minutes(), MedidoEm: ouro.Instante{Time: agora}, Descricao: "minutos desde o último evento no bronze"}
	if ultimo == nil {
		s.Situacao, s.Descricao = "alerta", "nenhum evento no bronze"
		return s
	}
	atraso := agora.Sub(ultimo.Time)
	minutos := float64(atraso.Round(time.Second)) / float64(time.Minute)
	minutos = float64(int(minutos*10)) / 10
	s.Valor = &minutos
	if atraso > atrasoMaximo {
		s.Situacao = "alerta"
		s.Descricao = fmt.Sprintf("a ingestão parou: último evento no bronze às %s", ultimo.Format("15:04:05"))
	}
	return s
}

// responderErro uses Problem Details (RFC 9457). The cause of a failure goes only to the log.
func responderErro(w http.ResponseWriter, r *http.Request, err error) {
	problema := &erroHTTP{http.StatusInternalServerError, "falha na consulta"}
	switch {
	case errors.As(err, &problema):
	case errors.Is(err, ouro.ErrNaoEncontrado):
		problema = &erroHTTP{http.StatusNotFound, "não encontrado na camada ouro"}
	case errors.Is(err, ouro.ErrNaoCalculada):
		problema = &erroHTTP{http.StatusServiceUnavailable, err.Error()}
	default:
		slog.Error("pedido falhou", "metodo", r.Method, "caminho", r.URL.Path, "erro", err)
	}
	w.Header().Set("Content-Type", "application/problem+json; charset=utf-8")
	w.WriteHeader(problema.status)
	_ = json.NewEncoder(w).Encode(map[string]any{"title": http.StatusText(problema.status), "status": problema.status, "detail": problema.detalhe})
}
