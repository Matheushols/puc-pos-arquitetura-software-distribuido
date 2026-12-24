// Package linhagem declares in OpenMetadata the step that this service does. The steps of dbt come from its manifest.
package linhagem

import (
	"bytes"
	"context"
	"encoding/json"
	"fmt"
	"io"
	"log/slog"
	"net/http"
	"net/url"
	"os"
	"strings"
	"time"
)

const (
	descricao = "Cálculo do pagamento mensal (serviço pagamento, Go)"
	intervalo = 30 * time.Second
	// The prefix of every table in the catalog: service and database.
	banco = "ordenha.ordenha."
)

// Aresta says that a table is calculated from another.
type Aresta struct {
	De   string `json:"de"`
	Para string `json:"para"`
}

// Arestas are the inputs and outputs of the monthly closing.
var Arestas = []Aresta{
	{"analitico.fct_qualidade_mensal", "operacional.pagamento"},
	{"analitico.fct_volume_mensal", "operacional.pagamento"},
	{"operacional.tabela_preco", "operacional.pagamento"},
	{"analitico.int_amostras_validadas", "operacional.pagamento_analise"},
	{"operacional.pagamento", "operacional.pagamento_componente"},
	{"operacional.pagamento", "operacional.pagamento_analise"},
}

// Catalogo is a client of the OpenMetadata API.
type Catalogo struct {
	URL   string
	Token func() string
	HTTP  *http.Client
}

// DoAmbiente reads the address and the token of the catalog. The token file appears when the catalog is loaded, so it is
// read again on every call.
func DoAmbiente() Catalogo {
	return Catalogo{
		URL: strings.TrimSuffix(os.Getenv("OPENMETADATA_URL"), "/"),
		Token: func() string {
			if token := os.Getenv("OPENMETADATA_TOKEN"); token != "" {
				return token
			}
			conteudo, _ := os.ReadFile(os.Getenv("OPENMETADATA_TOKEN_ARQUIVO"))
			return strings.TrimSpace(string(conteudo))
		},
		HTTP: &http.Client{Timeout: 10 * time.Second},
	}
}

func (c Catalogo) disponivel() bool { return c.URL != "" && c.Token() != "" }

// Registrar declares the edges. Declaring them again changes nothing.
func (c Catalogo) Registrar(ctx context.Context) error {
	for _, a := range Arestas {
		if err := c.registrarAresta(ctx, a); err != nil {
			return fmt.Errorf("linhagem %s -> %s: %w", a.De, a.Para, err)
		}
	}
	return nil
}

type referencia struct {
	ID   string `json:"id"`
	Tipo string `json:"type"`
}

func (c Catalogo) registrarAresta(ctx context.Context, a Aresta) error {
	de, err := c.tabela(ctx, a.De)
	if err != nil {
		return err
	}
	para, err := c.tabela(ctx, a.Para)
	if err != nil {
		return err
	}
	return c.chamar(ctx, http.MethodPut, "/v1/lineage", map[string]any{"edge": map[string]any{
		"fromEntity": de, "toEntity": para,
		"lineageDetails": map[string]string{"description": descricao, "source": "Manual"},
	}}, nil)
}

func (c Catalogo) tabela(ctx context.Context, nome string) (referencia, error) {
	tabela := referencia{Tipo: "table"}
	err := c.chamar(ctx, http.MethodGet, "/v1/tables/name/"+url.PathEscape(banco+nome), nil, &tabela)
	tabela.Tipo = "table"
	return tabela, err
}

func (c Catalogo) chamar(ctx context.Context, metodo, caminho string, corpo, destino any) error {
	var envio io.Reader
	if corpo != nil {
		conteudo, err := json.Marshal(corpo)
		if err != nil {
			return err
		}
		envio = bytes.NewReader(conteudo)
	}
	pedido, err := http.NewRequestWithContext(ctx, metodo, c.URL+caminho, envio)
	if err != nil {
		return err
	}
	pedido.Header.Set("Authorization", "Bearer "+c.Token())
	pedido.Header.Set("Content-Type", "application/json")
	resposta, err := c.HTTP.Do(pedido)
	if err != nil {
		return err
	}
	defer resposta.Body.Close()
	if resposta.StatusCode >= http.StatusBadRequest {
		return fmt.Errorf("%s %s respondeu %d", metodo, caminho, resposta.StatusCode)
	}
	if destino == nil {
		return nil
	}
	return json.NewDecoder(resposta.Body).Decode(destino)
}

// Pendencias remembers which closings the catalog does not know yet.
type Pendencias interface {
	HaFechamentoSemLinhagem(ctx context.Context) (bool, error)
	MarcarLinhagem(ctx context.Context, quando time.Time) error
}

// Acompanhar registers the lineage of the closings in the background. The payment never waits for the catalog, which is
// optional: what could not be registered is tried again.
func (c Catalogo) Acompanhar(ctx context.Context, pendencias Pendencias, agora func() time.Time) {
	relogio := time.NewTicker(intervalo)
	defer relogio.Stop()
	for {
		if err := c.registrarPendentes(ctx, pendencias, agora); err != nil && ctx.Err() == nil {
			slog.Warn("linhagem ainda não registrada", "erro", err)
		}
		select {
		case <-ctx.Done():
			return
		case <-relogio.C:
		}
	}
}

func (c Catalogo) registrarPendentes(ctx context.Context, pendencias Pendencias, agora func() time.Time) error {
	if !c.disponivel() {
		return nil
	}
	ha, err := pendencias.HaFechamentoSemLinhagem(ctx)
	if err != nil || !ha {
		return err
	}
	if err := c.Registrar(ctx); err != nil {
		return err
	}
	slog.Info("linhagem registrada no catálogo")
	return pendencias.MarcarLinhagem(ctx, agora())
}
