package http

import (
	"encoding/csv"
	"fmt"
	"log/slog"
	nethttp "net/http"
	"strconv"

	"github.com/go-chi/chi/v5"

	"ordenha/comum/problema"
	"ordenha/pagamento/internal/armazenamento"
	"ordenha/pagamento/internal/dadospessoais"
)

func (a API) fechar(w nethttp.ResponseWriter, r *nethttp.Request) error {
	m, err := mesDaRota(r)
	if err != nil {
		return err
	}
	resumo, err := a.Fechamento.Fechar(r.Context(), m, usuario(r).Login)
	return responder(w, nethttp.StatusOK, resumo, err)
}

func (a API) aprovar(w nethttp.ResponseWriter, r *nethttp.Request) error {
	m, err := mesDaRota(r)
	if err != nil {
		return err
	}
	aprovados, err := a.Fechamento.Aprovar(r.Context(), m)
	if err == nil {
		slog.InfoContext(r.Context(), "pagamentos aprovados", "mes", m, "total", aprovados, "usuario", usuario(r).Login)
	}
	return responder(w, nethttp.StatusOK, map[string]any{"mes": m, "aprovados": aprovados}, err)
}

func (a API) enviar(w nethttp.ResponseWriter, r *nethttp.Request) error {
	m, err := mesDaRota(r)
	if err != nil {
		return err
	}
	envio, err := a.Fechamento.Enviar(r.Context(), m, usuario(r).Login)
	return responder(w, nethttp.StatusCreated, envio, err)
}

// arquivoDoEnvio has bank accounts in clear, so each one read is recorded.
func (a API) arquivoDoEnvio(w nethttp.ResponseWriter, r *nethttp.Request) error {
	id, err := strconv.ParseInt(chi.URLParam(r, "envio"), 10, 64)
	if err != nil {
		return problema.NaoEncontrado("envio não encontrado")
	}
	pagamentos, err := a.Leituras.PagamentosDoEnvio(r.Context(), id)
	if err != nil {
		return err
	}
	if len(pagamentos) == 0 {
		return problema.NaoEncontrado("envio não encontrado")
	}
	linhas := [][]string{{"tipo", "produtor_id", "mes", "versao", "banco", "agencia", "conta", "valor"}}
	for _, p := range pagamentos {
		conta, err := a.conta(r, p.ProdutorID, fmt.Sprintf("arquivo do envio %d", id))
		if err != nil {
			return err
		}
		linhas = append(linhas, linhaDoERP(p, conta))
	}
	w.Header().Set("Content-Type", "text/csv; charset=utf-8")
	w.Header().Set("Content-Disposition", fmt.Sprintf(`attachment; filename="envio-%d.csv"`, id))
	w.Header().Set("Cache-Control", "no-store")
	return csv.NewWriter(w).WriteAll(linhas)
}

func linhaDoERP(p armazenamento.PagamentoDoEnvio, conta dadospessoais.Conta) []string {
	tipo := "PAGAMENTO"
	if p.Diferenca {
		tipo = "DIFERENCA"
	}
	return []string{tipo, strconv.Itoa(p.ProdutorID), p.Mes, strconv.Itoa(p.Versao), conta.Banco, conta.Agencia, conta.Numero,
		p.Valor.StringFixed(2)}
}

type dimensao struct {
	Dimensao   string `json:"dimensao"`
	Regras     int    `json:"regras"`
	Aprovadas  int    `json:"aprovadas"`
	Percentual int    `json:"percentual"`
}

func (a API) verQualidade(w nethttp.ResponseWriter, r *nethttp.Request) error {
	m, err := mesDaRota(r)
	if err != nil {
		return err
	}
	regras, verificadaEm, err := a.Leituras.Qualidade(r.Context(), m)
	if err != nil {
		return err
	}
	if len(regras) == 0 {
		return problema.NaoEncontrado("as regras ainda não rodaram para este mês")
	}
	problema.JSON(w, nethttp.StatusOK, map[string]any{
		"mes": m, "verificadaEm": verificadaEm, "dimensoes": porDimensao(regras), "regras": regras})
	return nil
}

// porDimensao expects the rules ordered by dimension.
func porDimensao(regras []armazenamento.Regra) []dimensao {
	var dimensoes []dimensao
	for _, r := range regras {
		if len(dimensoes) == 0 || dimensoes[len(dimensoes)-1].Dimensao != r.Dimensao {
			dimensoes = append(dimensoes, dimensao{Dimensao: r.Dimensao})
		}
		d := &dimensoes[len(dimensoes)-1]
		d.Regras++
		if r.Situacao == "APROVADA" {
			d.Aprovadas++
		}
		d.Percentual = 100 * d.Aprovadas / d.Regras
	}
	return dimensoes
}
