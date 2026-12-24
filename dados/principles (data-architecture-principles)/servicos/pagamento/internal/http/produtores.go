package http

import (
	nethttp "net/http"
	"time"

	"github.com/shopspring/decimal"

	"ordenha/comum/problema"
	"ordenha/pagamento/internal/acesso"
	"ordenha/pagamento/internal/armazenamento"
	"ordenha/pagamento/internal/contestacao"
	"ordenha/pagamento/internal/dadospessoais"
	"ordenha/pagamento/internal/fechamento"
	"ordenha/pagamento/internal/mes"
)

type componente struct {
	Componente    string           `json:"componente"`
	ValorMedido   *decimal.Decimal `json:"valorMedido"`
	Faixa         string           `json:"faixa"`
	ValorPorLitro string           `json:"valorPorLitro"`
}

type amostra struct {
	Codigo         string           `json:"codigo"`
	ContraprovaDe  *string          `json:"contraprovaDe,omitempty"`
	ColhidaEm      string           `json:"colhidaEm"`
	TemperaturaC   string           `json:"temperaturaC"`
	AnalisadaEm    *string          `json:"analisadaEm"`
	Gordura        *decimal.Decimal `json:"gorduraPct"`
	Proteina       *decimal.Decimal `json:"proteinaPct"`
	CCS            *decimal.Decimal `json:"ccsMil"`
	CBT            *decimal.Decimal `json:"cbtMil"`
	Situacao       string           `json:"situacao"`
	MotivoInvalida *string          `json:"motivoInvalida,omitempty"`
}

type versao struct {
	Versao         int               `json:"versao"`
	Status         fechamento.Status `json:"status"`
	Origem         fechamento.Origem `json:"origem"`
	Litros         string            `json:"litros"`
	PrecoLitro     *string           `json:"precoLitro"`
	ValorBruto     *string           `json:"valorBruto"`
	ValorAPagar    *string           `json:"valorAPagar"`
	TabelaPreco    string            `json:"tabelaPreco"`
	MotivoBloqueio string            `json:"motivoBloqueio,omitempty"`
	CalculadoEm    time.Time         `json:"calculadoEm"`
	Componentes    []componente      `json:"componentes"`
	// The situation of each analysis is the current one, even in an old version: it shows what was wrong with it.
	AnalisesUsadas []amostra `json:"analisesUsadas"`
}

type extrato struct {
	ProdutorID int     `json:"produtorId"`
	Produtor   string  `json:"produtor"`
	Mes        mes.Mes `json:"mes"`
	versao
	VersoesAnteriores []versao `json:"versoesAnteriores"`
}

func novoExtrato(produtorID int, m mes.Mes, e armazenamento.Extrato) extrato {
	versoes := make([]versao, len(e.Versoes))
	for i, p := range e.Versoes {
		versoes[i] = novaVersao(p, e.Amostras)
	}
	return extrato{produtorID, e.Produtor, m, versoes[0], versoes[1:]}
}

func novaVersao(p fechamento.Pagamento, amostras []armazenamento.Amostra) versao {
	v := versao{Versao: p.Versao, Status: p.Status, Origem: p.Origem, Litros: p.Litros.String(), TabelaPreco: p.TabelaVersao,
		MotivoBloqueio: p.MotivoBloqueio, CalculadoEm: p.CalculadoEm, Componentes: []componente{}, AnalisesUsadas: []amostra{}}
	if p.Valores != nil {
		v.PrecoLitro, v.ValorBruto, v.ValorAPagar = reais(p.Valores.PrecoLitro), reais(p.Valores.Bruto), reais(p.Valores.APagar)
	}
	for _, c := range p.Componentes {
		v.Componentes = append(v.Componentes, componente{c.Nome, c.ValorMedido, c.Faixa, *reais(c.ValorPorLitro)})
	}
	usadas := map[string]bool{}
	for _, codigo := range p.Analises {
		usadas[codigo] = true
	}
	for _, a := range amostras {
		if usadas[a.Codigo] {
			v.AnalisesUsadas = append(v.AnalisesUsadas, novaAmostra(a))
		}
	}
	return v
}

func novaAmostra(a armazenamento.Amostra) amostra {
	nova := amostra{Codigo: a.Codigo, ContraprovaDe: a.ContraprovaDe, ColhidaEm: dia(a.ColhidaEm),
		TemperaturaC: a.TemperaturaC.StringFixed(1), Gordura: a.Gordura, Proteina: a.Proteina, CCS: a.CCS, CBT: a.CBT,
		Situacao: a.Situacao, MotivoInvalida: a.MotivoInvalida}
	if a.AnalisadaEm != nil {
		data := dia(*a.AnalisadaEm)
		nova.AnalisadaEm = &data
	}
	return nova
}

func reais(valor decimal.Decimal) *string {
	texto := valor.StringFixed(2)
	return &texto
}

func (a API) verExtrato(w nethttp.ResponseWriter, r *nethttp.Request) error {
	produtor, m, err := pagamentoDaRota(r)
	if err != nil {
		return err
	}
	e, err := a.Leituras.Extrato(r.Context(), produtor, m)
	if err != nil {
		return err
	}
	if len(e.Versoes) == 0 {
		return contestacao.ErrSemPagamento
	}
	problema.JSON(w, nethttp.StatusOK, novoExtrato(produtor, m, e))
	return nil
}

func (a API) contestar(w nethttp.ResponseWriter, r *nethttp.Request) error {
	produtor, m, err := pagamentoDaRota(r)
	if err != nil {
		return err
	}
	var pedido struct {
		Motivo string `json:"motivo"`
	}
	if err := problema.Ler(w, r, &pedido); err != nil {
		return err
	}
	aberta, err := a.Contestacao.Abrir(r.Context(), produtor, m, pedido.Motivo)
	return responder(w, nethttp.StatusCreated, aberta, err)
}

func (a API) gravarDadosPessoais(w nethttp.ResponseWriter, r *nethttp.Request) error {
	produtor, err := produtorDaRota(r)
	if err != nil {
		return err
	}
	var pedido struct {
		CPF   string              `json:"cpf"`
		Conta dadospessoais.Conta `json:"conta"`
	}
	if err := problema.Ler(w, r, &pedido); err != nil {
		return err
	}
	cpf, valido := dadospessoais.LerCPF(pedido.CPF)
	var campos []problema.Campo
	if !valido {
		campos = append(campos, problema.Campo{Campo: "cpf", Mensagem: "CPF inválido"})
	}
	if !pedido.Conta.Valida() {
		campos = append(campos, problema.Campo{Campo: "conta", Mensagem: "informe banco (3 dígitos), agencia e numero"})
	}
	if len(campos) > 0 {
		return problema.Invalido(campos...)
	}
	cifrada, err := a.Cofre.CifrarConta(produtor, pedido.Conta)
	if err != nil {
		return err
	}
	existe, err := a.Leituras.GravarDadosPessoais(r.Context(), produtor, a.Cofre.HashDoCPF(cpf), cifrada)
	if err != nil {
		return err
	}
	if !existe {
		return problema.NaoEncontrado("produtor não encontrado")
	}
	w.WriteHeader(nethttp.StatusNoContent)
	return nil
}

func (a API) verConta(w nethttp.ResponseWriter, r *nethttp.Request) error {
	produtor, err := produtorDaRota(r)
	if err != nil {
		return err
	}
	const finalidade = "consulta da conta"
	if usuario(r).Papel != acesso.Financeiro {
		if err := a.Leituras.RegistrarAcessoNegado(r.Context(), produtor, usuario(r).Login, finalidade); err != nil {
			return err
		}
		return problema.Proibido("só o Financeiro vê a conta bancária, e esta tentativa foi registrada")
	}
	conta, err := a.conta(r, produtor, finalidade)
	return responder(w, nethttp.StatusOK, conta, err)
}

func (a API) conta(r *nethttp.Request, produtorID int, finalidade string) (dadospessoais.Conta, error) {
	cifrada, err := a.Leituras.ContaCifrada(r.Context(), produtorID, usuario(r).Login, finalidade)
	if err != nil {
		return dadospessoais.Conta{}, err
	}
	if cifrada == nil {
		return dadospessoais.Conta{}, problema.NaoEncontrado("produtor sem conta bancária cadastrada")
	}
	return a.Cofre.DecifrarConta(produtorID, cifrada)
}
