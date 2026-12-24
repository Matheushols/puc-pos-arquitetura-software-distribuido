package http

import (
	nethttp "net/http"

	"ordenha/comum/problema"
	"ordenha/pagamento/internal/contestacao"
	"ordenha/pagamento/internal/linhagem"
)

const linhagemNoCatalogo = "/table/ordenha.ordenha.operacional.pagamento/lineage"

type casoContestado struct {
	contestacao.Contestacao
	Extrato extrato `json:"extrato"`
	// Every sample of the month, including the ones that no version used.
	Amostras []amostra `json:"amostrasDoMes"`
	Linhagem struct {
		Arestas  []linhagem.Aresta `json:"arestas"`
		Catalogo string            `json:"catalogo"`
	} `json:"linhagem"`
}

func (a API) listarContestacoes(w nethttp.ResponseWriter, r *nethttp.Request) error {
	lista, err := a.Leituras.Contestacoes(r.Context(), r.URL.Query().Get("status"))
	return responder(w, nethttp.StatusOK, lista, err)
}

// verContestacao puts together what the analyst needs to decide: the calculation record, the samples and the lineage.
func (a API) verContestacao(w nethttp.ResponseWriter, r *nethttp.Request) error {
	id, err := idDaRota(r)
	if err != nil {
		return err
	}
	c, err := a.Leituras.Contestacao(r.Context(), id)
	if err != nil {
		return err
	}
	e, err := a.Leituras.Extrato(r.Context(), c.ProdutorID, c.Mes)
	if err != nil {
		return err
	}
	caso := casoContestado{Contestacao: c, Extrato: novoExtrato(c.ProdutorID, c.Mes, e), Amostras: make([]amostra, len(e.Amostras))}
	for i, am := range e.Amostras {
		caso.Amostras[i] = novaAmostra(am)
	}
	caso.Linhagem.Arestas = linhagem.Arestas
	caso.Linhagem.Catalogo = a.CatalogoURL + linhagemNoCatalogo
	problema.JSON(w, nethttp.StatusOK, caso)
	return nil
}

func (a API) assumirContestacao(w nethttp.ResponseWriter, r *nethttp.Request) error {
	id, err := idDaRota(r)
	if err != nil {
		return err
	}
	if err := a.Contestacao.Assumir(r.Context(), id); err != nil {
		return err
	}
	w.WriteHeader(nethttp.StatusNoContent)
	return nil
}

func (a API) responderContestacao(w nethttp.ResponseWriter, r *nethttp.Request) error {
	id, err := idDaRota(r)
	if err != nil {
		return err
	}
	var pedido struct {
		Resultado contestacao.Resultado `json:"resultado"`
		Resposta  string                `json:"resposta"`
	}
	if err := problema.Ler(w, r, &pedido); err != nil {
		return err
	}
	respondida, err := a.Contestacao.Responder(r.Context(), id, pedido.Resultado, pedido.Resposta)
	return responder(w, nethttp.StatusOK, respondida, err)
}
