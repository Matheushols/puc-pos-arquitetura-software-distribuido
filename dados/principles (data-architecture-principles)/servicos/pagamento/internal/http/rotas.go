// Package http exposes the payments to the finance team, the curators and the producers.
package http

import (
	"context"
	"errors"
	"log/slog"
	nethttp "net/http"
	"strconv"
	"time"

	"github.com/go-chi/chi/v5"
	"github.com/go-chi/chi/v5/middleware"
	"github.com/google/uuid"

	"ordenha/comum/documentacao"
	"ordenha/comum/problema"
	"ordenha/pagamento/internal/acesso"
	"ordenha/pagamento/internal/armazenamento"
	"ordenha/pagamento/internal/contestacao"
	"ordenha/pagamento/internal/dadospessoais"
	"ordenha/pagamento/internal/fechamento"
	"ordenha/pagamento/internal/mes"
)

// API gathers what the routes use.
type API struct {
	Fechamento  fechamento.Servico
	Contestacao contestacao.Servico
	Leituras    armazenamento.Armazem
	Portaria    *acesso.Portaria
	Cofre       *dadospessoais.Cofre
	// CatalogoURL is the address of OpenMetadata in the analyst's browser.
	CatalogoURL string
}

// rota is a handler that returns its error instead of writing it.
type rota func(w nethttp.ResponseWriter, r *nethttp.Request) error

func (f rota) ServeHTTP(w nethttp.ResponseWriter, r *nethttp.Request) {
	if err := f(w, r); err != nil {
		problema.Responder(w, r, traduzir(err))
	}
}

// Rotas builds the API.
func (a API) Rotas() nethttp.Handler {
	r := chi.NewRouter()
	r.Use(middleware.Recoverer)
	documentacao.Publicar(r, "Ordenha - Pagamento", Contrato)
	r.Get("/saude", func(w nethttp.ResponseWriter, _ *nethttp.Request) {
		problema.JSON(w, nethttp.StatusOK, map[string]string{"status": "UP"})
	})
	r.Group(func(r chi.Router) {
		r.Use(a.autenticar)
		financeiro := r.With(exigir(acesso.Financeiro))
		financeiro.Method("POST", "/fechamentos/{mes}", rota(a.fechar))
		financeiro.Method("POST", "/fechamentos/{mes}/aprovacao", rota(a.aprovar))
		financeiro.Method("POST", "/fechamentos/{mes}/envio", rota(a.enviar))
		financeiro.Method("GET", "/envios/{envio}/arquivo", rota(a.arquivoDoEnvio))
		financeiro.Method("GET", "/contestacoes", rota(a.listarContestacoes))
		financeiro.Method("GET", "/contestacoes/{id}", rota(a.verContestacao))
		financeiro.Method("POST", "/contestacoes/{id}/analise", rota(a.assumirContestacao))
		financeiro.Method("POST", "/contestacoes/{id}/resposta", rota(a.responderContestacao))
		financeiro.Method("PUT", "/produtores/{produtor}/dados-pessoais", rota(a.gravarDadosPessoais))
		// Without exigir: a refusal here must also be recorded.
		r.Method("GET", "/produtores/{produtor}/conta-bancaria", rota(a.verConta))
		r.With(exigir(acesso.Financeiro, acesso.Curador)).Method("GET", "/qualidade/{mes}", rota(a.verQualidade))
		r.Method("GET", "/produtores/{produtor}/pagamentos/{mes}", rota(a.verExtrato))
		r.Method("POST", "/produtores/{produtor}/pagamentos/{mes}/contestacoes", rota(a.contestar))
	})
	return r
}

type chaveDoUsuario struct{}

func usuario(r *nethttp.Request) acesso.Usuario {
	u, _ := r.Context().Value(chaveDoUsuario{}).(acesso.Usuario)
	return u
}

func (a API) autenticar(proximo nethttp.Handler) nethttp.Handler {
	return rota(func(w nethttp.ResponseWriter, r *nethttp.Request) error {
		login, senha, _ := r.BasicAuth()
		u, err := a.Portaria.Autenticar(r.Context(), login, senha)
		if err != nil {
			return err
		}
		proximo.ServeHTTP(w, r.WithContext(context.WithValue(r.Context(), chaveDoUsuario{}, u)))
		return nil
	})
}

func exigir(papeis ...acesso.Papel) func(nethttp.Handler) nethttp.Handler {
	return func(proximo nethttp.Handler) nethttp.Handler {
		return rota(func(w nethttp.ResponseWriter, r *nethttp.Request) error {
			for _, papel := range papeis {
				if usuario(r).Papel == papel {
					proximo.ServeHTTP(w, r)
					return nil
				}
			}
			slog.WarnContext(r.Context(), "acesso negado", "usuario", usuario(r).Login, "caminho", r.URL.Path)
			return problema.Proibido("seu papel não permite esta operação")
		})
	}
}

func mesDaRota(r *nethttp.Request) (mes.Mes, error) {
	m, err := mes.Ler(chi.URLParam(r, "mes"))
	if err != nil {
		return "", problema.Invalido(problema.Campo{Campo: "mes", Mensagem: "use AAAA-MM"})
	}
	return m, nil
}

func produtorDaRota(r *nethttp.Request) (int, error) {
	id, err := strconv.ParseInt(chi.URLParam(r, "produtor"), 10, 32)
	if err != nil || id < 1 {
		return 0, problema.Invalido(problema.Campo{Campo: "produtor", Mensagem: "deve ser um número"})
	}
	return int(id), nil
}

// pagamentoDaRota also checks that the user can see this producer.
func pagamentoDaRota(r *nethttp.Request) (int, mes.Mes, error) {
	produtor, err := produtorDaRota(r)
	if err != nil {
		return 0, "", err
	}
	if !usuario(r).VePagamentosDe(produtor) {
		slog.WarnContext(r.Context(), "acesso negado", "usuario", usuario(r).Login, "caminho", r.URL.Path)
		return 0, "", problema.Proibido("você só pode ver os próprios pagamentos")
	}
	m, err := mesDaRota(r)
	return produtor, m, err
}

func idDaRota(r *nethttp.Request) (uuid.UUID, error) {
	id, err := uuid.Parse(chi.URLParam(r, "id"))
	if err != nil {
		return id, contestacao.ErrNaoEncontrada
	}
	return id, nil
}

var conflitos = []error{fechamento.ErrMesEmAndamento, fechamento.ErrSemVerificacao, fechamento.ErrSemColetas,
	fechamento.ErrSemTabela, fechamento.ErrNadaParaEnviar, fechamento.ErrRecalculoIgual, fechamento.ErrRecalculoBarrado,
	contestacao.ErrPagamentoAberto, contestacao.ErrForaDoPrazo, contestacao.ErrTransicao}

func traduzir(err error) error {
	var semConta fechamento.SemConta
	switch {
	case errors.Is(err, acesso.ErrCredenciais):
		return problema.NaoAutenticado()
	case errors.Is(err, contestacao.ErrNaoEncontrada), errors.Is(err, contestacao.ErrSemPagamento):
		return problema.NaoEncontrado(err.Error())
	case errors.Is(err, contestacao.ErrMotivo):
		return problema.Invalido(problema.Campo{Campo: "motivo", Mensagem: err.Error()})
	case errors.Is(err, contestacao.ErrResposta):
		return problema.Invalido(problema.Campo{Campo: "resposta", Mensagem: err.Error()})
	case errors.As(err, &semConta):
		return problema.Conflito(err.Error())
	}
	for _, conflito := range conflitos {
		if errors.Is(err, conflito) {
			return problema.Conflito(conflito.Error())
		}
	}
	return err
}

func responder(w nethttp.ResponseWriter, status int, valor any, err error) error {
	if err == nil {
		problema.JSON(w, status, valor)
	}
	return err
}

func dia(t time.Time) string { return t.Format(time.DateOnly) }
