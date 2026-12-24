package main

import (
	"bytes"
	"cmp"
	"context"
	"errors"
	"fmt"
	"log/slog"
	"net"
	"net/http"
	"os"
	"strings"
	"sync"
	"time"

	"cuidar/plataforma/internal/armazenamento"
	"cuidar/plataforma/internal/catalogo"
	"cuidar/plataforma/internal/dominio"
	"cuidar/plataforma/internal/permissoes"
	"cuidar/plataforma/internal/registro"
	"cuidar/plataforma/internal/relogio"
)

const portaCatalogo = ":8090"

// plataforma is the only process with the credential that manages the buckets.
type plataforma struct {
	dominios    dominio.Dominios
	registro    *registro.Registro
	armazem     *armazenamento.Armazem
	agora       relogio.Relogio
	identidades string // file read by the storage. Empty outside of the Compose environment.
	trava       sync.Mutex
}

func novaPlataforma() (*plataforma, error) {
	dominios, err := dominio.Carregar(pastaGovernanca())
	if err != nil {
		return nil, err
	}
	configuracao, err := armazenamento.DoAmbiente()
	if err != nil {
		return nil, err
	}
	armazem, err := armazenamento.Novo(configuracao)
	if err != nil {
		return nil, err
	}
	agora, err := relogio.DoAmbiente()
	return &plataforma{dominios: dominios, registro: registro.Novo(armazem, dominios), armazem: armazem, agora: agora,
		identidades: os.Getenv("MALHA_IDENTIDADES")}, err
}

// identidadesIniciais writes the file that the storage needs to start.
func identidadesIniciais(context.Context, argumentos) error {
	dominios, err := dominio.Carregar(pastaGovernanca())
	if err != nil {
		return err
	}
	arquivo := os.Getenv("MALHA_IDENTIDADES")
	atual, err := os.ReadFile(arquivo)
	if err != nil && !errors.Is(err, os.ErrNotExist) {
		return err
	}
	conteudo, err := permissoes.Iniciais(dominios, atual, os.Getenv)
	if err != nil {
		return err
	}
	return permissoes.Gravar(arquivo, conteudo)
}

func (p *plataforma) atualizarPermissoes(ctx context.Context) error {
	p.trava.Lock()
	defer p.trava.Unlock()
	malha, err := p.registro.Carregar(ctx)
	if err != nil {
		return err
	}
	conteudo, err := permissoes.Gerar(p.dominios, malha, os.Getenv)
	if err != nil {
		return err
	}
	return permissoes.Gravar(p.identidades, conteudo)
}

func gerarCatalogo(ctx context.Context, a argumentos) error {
	p, err := novaPlataforma()
	if err != nil {
		return err
	}
	if endereco := a.opcoes["servir"]; endereco != "" {
		return p.servir(ctx, endereco)
	}
	pagina, err := p.pagina(ctx)
	if err != nil {
		return err
	}
	arquivo := cmp.Or(a.opcoes["saida"], "catalogo.html")
	if err := os.WriteFile(arquivo, pagina, 0o644); err != nil {
		return err
	}
	fmt.Println("catálogo em", arquivo)
	return nil
}

func (p *plataforma) pagina(ctx context.Context) ([]byte, error) {
	malha, err := p.registro.Carregar(ctx)
	if err != nil {
		return nil, err
	}
	var pagina bytes.Buffer
	err = catalogo.Escrever(&pagina, malha, p.dominios, p.agora().Em)
	return pagina.Bytes(), err
}

func (p *plataforma) servir(ctx context.Context, endereco string) error {
	for _, d := range p.dominios {
		if err := p.armazem.GarantirBucket(ctx, d.Bucket); err != nil {
			return err
		}
	}
	if err := p.atualizarPermissoes(ctx); err != nil {
		return err
	}
	servidor := &http.Server{Addr: endereco, Handler: p.rotas(), ReadHeaderTimeout: 5 * time.Second}
	go func() {
		<-ctx.Done()
		limite, cancelar := context.WithTimeout(context.Background(), 5*time.Second)
		defer cancelar()
		_ = servidor.Shutdown(limite)
	}()
	slog.Info("catálogo no ar", "endereco", endereco)
	if err := servidor.ListenAndServe(); !errors.Is(err, http.ErrServerClosed) {
		return err
	}
	return nil
}

func (p *plataforma) rotas() http.Handler {
	rotas := http.NewServeMux()
	rotas.HandleFunc("GET /saude", func(w http.ResponseWriter, _ *http.Request) { w.WriteHeader(http.StatusNoContent) })
	rotas.HandleFunc("GET /{$}", func(w http.ResponseWriter, r *http.Request) {
		pagina, err := p.pagina(r.Context())
		if err != nil {
			falhar(w, "gerar o catálogo", err)
			return
		}
		w.Header().Set("Content-Type", "text/html; charset=utf-8")
		w.Header().Set("Content-Security-Policy", "default-src 'none'; style-src 'unsafe-inline'")
		_, _ = w.Write(pagina)
	})
	// Needs no credential: it only recalculates the permissions from what the domains have already recorded.
	rotas.HandleFunc("POST /permissoes", func(w http.ResponseWriter, r *http.Request) {
		if err := p.atualizarPermissoes(r.Context()); err != nil {
			falhar(w, "atualizar as permissões", err)
			return
		}
		w.WriteHeader(http.StatusNoContent)
	})
	return rotas
}

func falhar(w http.ResponseWriter, tarefa string, err error) {
	slog.Error(tarefa, "erro", err)
	http.Error(w, "não foi possível "+tarefa, http.StatusInternalServerError)
}

// pedirPermissoes asks the platform to apply the new consumer. Without MALHA_PLATAFORMA there is nobody to ask.
func pedirPermissoes(ctx context.Context) error {
	endereco := os.Getenv("MALHA_PLATAFORMA")
	if endereco == "" {
		return nil
	}
	return chamar(ctx, http.MethodPost, strings.TrimSuffix(endereco, "/")+"/permissoes")
}

func saude(ctx context.Context, _ argumentos) error {
	return chamar(ctx, http.MethodGet, "http://"+net.JoinHostPort("127.0.0.1", strings.TrimPrefix(portaCatalogo, ":"))+"/saude")
}

func chamar(ctx context.Context, metodo, endereco string) error {
	ctx, cancelar := context.WithTimeout(ctx, 15*time.Second)
	defer cancelar()
	pedido, err := http.NewRequestWithContext(ctx, metodo, endereco, nil)
	if err != nil {
		return err
	}
	resposta, err := http.DefaultClient.Do(pedido)
	if err != nil {
		return err
	}
	defer func() { _ = resposta.Body.Close() }()
	if resposta.StatusCode != http.StatusNoContent {
		return fmt.Errorf("%s respondeu %s", endereco, resposta.Status)
	}
	return nil
}
