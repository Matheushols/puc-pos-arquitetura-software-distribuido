// Package api serves the catalog and the metadata of the mesh over HTTP, with the OpenAPI contract and Swagger UI.
//
// It never returns the data of a product: the platform has the credential that reads everything, and the permission to read
// belongs to the registered consumers.
package api

import (
	"bytes"
	"context"
	_ "embed"
	"encoding/json"
	"errors"
	"fmt"
	"io"
	"log/slog"
	"net/http"
	"strings"

	"github.com/swaggest/swgui/v5emb"

	"cuidar/plataforma/internal/catalogo"
	"cuidar/plataforma/internal/contrato"
	"cuidar/plataforma/internal/dominio"
	"cuidar/plataforma/internal/politicas"
	"cuidar/plataforma/internal/publicacao"
	"cuidar/plataforma/internal/registro"
	"cuidar/plataforma/internal/relogio"
)

const (
	paginaSwagger   = "/swagger-ui/"
	caminhoContrato = "/openapi.yaml"
	tamanhoMaximo   = 256 << 10
)

// openapi is checked against the routes in the tests.
//
//go:embed openapi.yaml
var openapi []byte

// API is what the routes need from the platform.
type API struct {
	Dominios   dominio.Dominios
	Politicas  politicas.Politicas
	Agora      relogio.Relogio
	Carregar   func(context.Context) (*registro.Malha, error)
	Permissoes func(context.Context) error
}

// erroHTTP is an answer to a wrong request. Any other error is a failure of the platform.
type erroHTTP struct {
	status  int
	detalhe string
}

func (e *erroHTTP) Error() string { return e.detalhe }

func naoEncontrado(formato string, argumentos ...any) error {
	return &erroHTTP{http.StatusNotFound, fmt.Sprintf(formato, argumentos...)}
}

type tratador func(w http.ResponseWriter, r *http.Request) error

func (a API) tabela() map[string]tratador {
	return map[string]tratador{
		"GET /{$}":           a.pagina,
		"GET /saude":         func(w http.ResponseWriter, _ *http.Request) error { w.WriteHeader(http.StatusNoContent); return nil },
		"GET /produtos":      a.produtos,
		"GET /produtos/{id}": a.produto,
		"GET /produtos/{id}/versoes/{versao}/contrato": a.contrato,
		"GET /dominios":                   a.dominios,
		"GET /dominios/{nome}/avisos":     a.avisos,
		"GET /politicas":                  a.politicas,
		"POST /contratos/validacao":       a.validar,
		"POST /contratos/compatibilidade": a.compatibilidade,
		"POST /permissoes":                a.permissoes,
	}
}

// Rotas returns the routes of the service.
func (a API) Rotas() http.Handler {
	rotas := http.NewServeMux()
	for padrao, tratar := range a.tabela() {
		rotas.HandleFunc(padrao, func(w http.ResponseWriter, r *http.Request) {
			if err := tratar(w, r); err != nil {
				responderErro(w, r, err)
			}
		})
	}
	rotas.HandleFunc("GET "+caminhoContrato, func(w http.ResponseWriter, _ *http.Request) { responderYAML(w, openapi) })
	rotas.Handle("GET "+paginaSwagger, v5emb.New("Cuidar - Malha de dados", caminhoContrato, paginaSwagger))
	return rotas
}

func (a API) pagina(w http.ResponseWriter, r *http.Request) error {
	malha, err := a.Carregar(r.Context())
	if err != nil {
		return err
	}
	var pagina bytes.Buffer
	if err := catalogo.Escrever(&pagina, malha, a.Dominios, a.Agora().Em); err != nil {
		return err
	}
	w.Header().Set("Content-Type", "text/html; charset=utf-8")
	w.Header().Set("Content-Security-Policy", "default-src 'none'; style-src 'unsafe-inline'")
	_, _ = w.Write(pagina.Bytes())
	return nil
}

func (a API) produtos(w http.ResponseWriter, r *http.Request) error {
	filtro := r.URL.Query().Get("dominio")
	if filtro != "" {
		if _, err := a.Dominios.PorNome(filtro); err != nil {
			return naoEncontrado("%s", err)
		}
	}
	itens, _, err := a.itens(r.Context())
	if err != nil {
		return err
	}
	resumos := []resumo{}
	for _, item := range itens {
		if filtro == "" || item.Dominio.Nome == filtro {
			resumos = append(resumos, resumir(item))
		}
	}
	return responder(w, resumos)
}

func (a API) produto(w http.ResponseWriter, r *http.Request) error {
	id := r.PathValue("id")
	itens, _, err := a.itens(r.Context())
	if err != nil {
		return err
	}
	versoes := []detalhe{}
	for _, item := range itens {
		if item.Contrato.ID == id {
			versoes = append(versoes, detalhar(item))
		}
	}
	if len(versoes) == 0 {
		return naoEncontrado("%s ainda não foi publicado", id)
	}
	return responder(w, versoes)
}

func (a API) itens(ctx context.Context) ([]catalogo.Item, *registro.Malha, error) {
	malha, err := a.Carregar(ctx)
	if err != nil {
		return nil, nil, err
	}
	itens, err := catalogo.Montar(malha, a.Dominios, a.Agora().Em)
	return itens, malha, err
}

func (a API) contrato(w http.ResponseWriter, r *http.Request) error {
	maior, err := contrato.LerMaior(r.PathValue("versao"))
	if err != nil {
		return &erroHTTP{http.StatusBadRequest, err.Error()}
	}
	malha, err := a.Carregar(r.Context())
	if err != nil {
		return err
	}
	versao, existe := malha.Ultima(r.PathValue("id"), maior)
	if !existe {
		return naoEncontrado("%s não tem a versão v%d", r.PathValue("id"), maior)
	}
	responderYAML(w, []byte(versao.Contrato))
	return nil
}

func (a API) dominios(w http.ResponseWriter, _ *http.Request) error {
	dominios := []dominioJSON{}
	for _, d := range a.Dominios {
		dominios = append(dominios, dominioJSON(d))
	}
	return responder(w, dominios)
}

func (a API) avisos(w http.ResponseWriter, r *http.Request) error {
	d, err := a.Dominios.PorNome(r.PathValue("nome"))
	if err != nil {
		return naoEncontrado("%s", err)
	}
	malha, err := a.Carregar(r.Context())
	if err != nil {
		return err
	}
	avisos := []avisoJSON{}
	for _, aviso := range malha.Avisos(d.Nome) {
		avisos = append(avisos, avisar(aviso))
	}
	return responder(w, avisos)
}

func (a API) politicas(w http.ResponseWriter, _ *http.Request) error {
	pacotes, err := a.Politicas.Pacotes()
	if err != nil {
		return err
	}
	return responder(w, pacotes)
}

func (a API) validar(w http.ResponseWriter, r *http.Request) error {
	c, err := a.lerContrato(w, r)
	if err != nil {
		return err
	}
	servico := publicacao.Servico{Politicas: a.Politicas}
	resultado := validacao{Produto: c.ID, Versao: c.Versao.String(), Valido: true, Violacoes: []string{}}
	err = servico.Validar(r.Context(), c)
	var recusa *publicacao.Recusa
	if errors.As(err, &recusa) {
		resultado.Valido, resultado.Violacoes = false, recusa.Detalhes
	} else if err != nil {
		return err
	}
	return responder(w, resultado)
}

func (a API) compatibilidade(w http.ResponseWriter, r *http.Request) error {
	c, err := a.lerContrato(w, r)
	if err != nil {
		return err
	}
	malha, err := a.Carregar(r.Context())
	if err != nil {
		return err
	}
	servico := publicacao.Servico{Politicas: a.Politicas}
	resultado, err := servico.Comparar(malha, c)
	if err != nil {
		return err
	}
	return responder(w, comparar(c, resultado))
}

// lerContrato reads the body and checks the format. The owner comes from the id, as there is no folder here.
func (a API) lerContrato(w http.ResponseWriter, r *http.Request) (*contrato.Contrato, error) {
	documento, err := io.ReadAll(http.MaxBytesReader(w, r.Body, tamanhoMaximo))
	if err != nil {
		return nil, &erroHTTP{http.StatusRequestEntityTooLarge, "o contrato passa de 256 KB"}
	}
	c, err := contrato.Interpretar(documento)
	if err != nil {
		return nil, &erroHTTP{http.StatusBadRequest, "o corpo não é um contrato em YAML: " + err.Error()}
	}
	dono, err := a.Dominios.DoProduto(c.ID)
	if err != nil {
		return nil, &erroHTTP{http.StatusUnprocessableEntity, err.Error()}
	}
	if err := c.Validar(dono.Nome, dono.Bucket, strings.TrimPrefix(c.ID, dono.Bucket+".")); err != nil {
		return nil, &erroHTTP{http.StatusUnprocessableEntity, err.Error()}
	}
	return c, nil
}

// permissoes needs no credential: it only recalculates the permissions from what the domains have already recorded.
func (a API) permissoes(w http.ResponseWriter, r *http.Request) error {
	if err := a.Permissoes(r.Context()); err != nil {
		return err
	}
	w.WriteHeader(http.StatusNoContent)
	return nil
}

func responder(w http.ResponseWriter, corpo any) error {
	w.Header().Set("Content-Type", "application/json; charset=utf-8")
	return json.NewEncoder(w).Encode(corpo)
}

func responderYAML(w http.ResponseWriter, corpo []byte) {
	w.Header().Set("Content-Type", "application/yaml; charset=utf-8")
	_, _ = w.Write(corpo)
}

// responderErro uses Problem Details (RFC 9457). The cause of a failure goes only to the log.
func responderErro(w http.ResponseWriter, r *http.Request, err error) {
	problema := &erroHTTP{http.StatusInternalServerError, "falha na plataforma"}
	if !errors.As(err, &problema) {
		slog.Error("pedido falhou", "metodo", r.Method, "caminho", r.URL.Path, "erro", err)
	}
	w.Header().Set("Content-Type", "application/problem+json; charset=utf-8")
	w.WriteHeader(problema.status)
	_ = json.NewEncoder(w).Encode(map[string]any{"title": http.StatusText(problema.status), "status": problema.status, "detail": problema.detalhe})
}
