package api

import (
	"time"

	"cuidar/plataforma/internal/catalogo"
	"cuidar/plataforma/internal/contrato"
	"cuidar/plataforma/internal/publicacao"
	"cuidar/plataforma/internal/registro"
)

type dominioJSON struct {
	Nome   string `json:"nome"`
	Bucket string `json:"bucket"`
	Dono   string `json:"dono"`
}

type resumo struct {
	ID              string    `json:"id"`
	Versao          string    `json:"versao"`
	Dominio         string    `json:"dominio"`
	Dono            string    `json:"dono"`
	Tipo            string    `json:"tipo"`
	Classificacao   string    `json:"classificacao"`
	ContemDadoSaude bool      `json:"contemDadoSaude"`
	SLOEmDia        bool      `json:"sloEmDia"`
	PublicadoEm     time.Time `json:"publicadoEm"`
}

func resumir(i catalogo.Item) resumo {
	c := i.Contrato
	return resumo{ID: c.ID, Versao: c.Versao.String(), Dominio: i.Dominio.Nome, Dono: c.Dono(), Tipo: c.Adicional("tipo"),
		Classificacao: c.Adicional("classificacao"), ContemDadoSaude: c.Adicional("contemDadoSaude") == "true", SLOEmDia: i.EmDia,
		PublicadoEm: i.Publicacao.PublicadaEm}
}

type campo struct {
	Nome        string `json:"nome"`
	Tipo        string `json:"tipo"`
	Obrigatorio bool   `json:"obrigatorio"`
	Descricao   string `json:"descricao"`
}

type detalhe struct {
	resumo
	Proposito       string               `json:"proposito"`
	Limitacoes      string               `json:"limitacoes"`
	Caminho         string               `json:"caminho"`
	Linhas          int64                `json:"linhas"`
	ProximaAte      time.Time            `json:"proximaPublicacaoAte"`
	PodeSerRetirada *time.Time           `json:"podeSerRetiradaEm"`
	Campos          []campo              `json:"campos"`
	Verificacoes    []registro.Resultado `json:"verificacoes"`
	Entradas        []registro.Entrada   `json:"entradas"`
	Consumidores    []registro.Consumo   `json:"consumidores"`
}

func detalhar(i catalogo.Item) detalhe {
	d := detalhe{resumo: resumir(i), Proposito: i.Contrato.Descricao.Proposito, Limitacoes: i.Contrato.Descricao.Limitacoes,
		Caminho: i.Publicacao.Caminho, Linhas: i.Publicacao.Linhas, ProximaAte: i.Validade, PodeSerRetirada: opcional(i.Retirada),
		Verificacoes: naoNula(i.Publicacao.Verificacoes), Entradas: naoNula(i.Publicacao.Entradas), Consumidores: naoNula(i.Consumidores)}
	for _, c := range i.Contrato.Tabela().Campos {
		d.Campos = append(d.Campos, campo{c.Nome, c.Tipo, c.Obrigatorio, c.Descricao})
	}
	return d
}

type avisoJSON struct {
	Produto     string     `json:"produto"`
	Versao      string     `json:"versao"`
	PublicadaEm time.Time  `json:"publicadaEm"`
	Mudancas    []string   `json:"mudancas"`
	Uso         string     `json:"uso"`
	VersaoEmUso int        `json:"versaoMaiorEmUso"`
	Prazo       *time.Time `json:"versaoEmUsoPodeSerRetiradaEm"`
}

func avisar(a registro.Aviso) avisoJSON {
	return avisoJSON{a.Versao.Produto, a.Versao.Versao, a.Versao.AprovadaEm, naoNula(a.Versao.Mudancas), a.Consumo.Uso, a.Consumo.Maior, opcional(a.Prazo)}
}

type validacao struct {
	Produto   string   `json:"produto"`
	Versao    string   `json:"versao"`
	Valido    bool     `json:"valido"`
	Violacoes []string `json:"violacoes"`
}

type afetado struct {
	Uso   string `json:"uso"`
	Maior int    `json:"versaoMaior"`
}

type comparacao struct {
	Produto            string    `json:"produto"`
	PrimeiraPublicacao bool      `json:"primeiraPublicacao"`
	De                 string    `json:"de,omitempty"`
	Para               string    `json:"para"`
	Compativel         bool      `json:"compativel"`
	Mudancas           []string  `json:"mudancas"`
	Afetados           []afetado `json:"consumidoresAfetados"`
	PodePublicar       bool      `json:"versaoSuficiente"`
	VersaoMinima       string    `json:"versaoMinima,omitempty"`
}

func comparar(c *contrato.Contrato, r publicacao.Compatibilidade) comparacao {
	resposta := comparacao{Produto: c.ID, Para: c.Versao.String(), PrimeiraPublicacao: r.Primeira, Compativel: true, PodePublicar: true,
		Mudancas: []string{}, Afetados: []afetado{}}
	if r.Primeira {
		return resposta
	}
	resposta.De, resposta.Compativel, resposta.PodePublicar = r.De.String(), r.Exigido() < contrato.Maior, r.Suficiente()
	resposta.VersaoMinima = r.De.Minima(r.Exigido()).String()
	for _, m := range r.Mudancas {
		resposta.Mudancas = append(resposta.Mudancas, m.Descricao)
	}
	for _, a := range r.Afetados {
		resposta.Afetados = append(resposta.Afetados, afetado{a.Uso, a.Maior})
	}
	return resposta
}

func opcional(t time.Time) *time.Time {
	if t.IsZero() {
		return nil
	}
	return &t
}

// naoNula makes an empty list appear as [] and not as null.
func naoNula[T any](lista []T) []T {
	if lista == nil {
		return []T{}
	}
	return lista
}
