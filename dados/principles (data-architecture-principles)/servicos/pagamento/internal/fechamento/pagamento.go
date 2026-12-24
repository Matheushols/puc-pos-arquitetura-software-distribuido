// Package fechamento calculates the payments of a month and takes them to the ERP.
package fechamento

import (
	"slices"
	"strings"
	"time"

	"github.com/shopspring/decimal"

	"ordenha/pagamento/internal/mes"
	"ordenha/pagamento/internal/preco"
)

// Status is where a payment is in its life cycle (section 18.2).
type Status string

// The statuses of a payment.
const (
	Calculado   Status = "CALCULADO"
	Bloqueado   Status = "BLOQUEADO"
	Aprovado    Status = "APROVADO"
	Enviado     Status = "ENVIADO"
	Contestado  Status = "CONTESTADO"
	Recalculado Status = "RECALCULADO"
)

// Origem is who calculated the payment.
type Origem string

// The origins of a payment.
const (
	DoOrdenha  Origem = "ORDENHA"
	DaPlanilha Origem = "PLANILHA"
)

// Valores are the amounts of a payment.
type Valores struct {
	PrecoLitro decimal.Decimal
	Bruto      decimal.Decimal
	// APagar is the gross value, or only the difference when the version corrects one already sent.
	APagar decimal.Decimal
}

// Pagamento is a version of the calculation for a producer and a month, with its record (RN08).
type Pagamento struct {
	ProdutorID     int
	Mes            mes.Mes
	Versao         int
	Origem         Origem
	Litros         decimal.Decimal
	Valores        *Valores // nil when there is no quality to calculate the price
	TabelaVersao   string
	Status         Status
	MotivoBloqueio string
	CalculadoEm    time.Time
	Componentes    []preco.Componente
	Analises       []string
}

// Insumo is what the official models say about a producer in the month. Without valid samples, Medias is nil.
type Insumo struct {
	ProdutorID int
	Litros     decimal.Decimal
	Medias     *preco.Medias
	Analises   []string
}

// Verificacao is the result of the quality rules for the month.
type Verificacao struct {
	// EmDia is false when the models failed, or when they changed after the rules ran.
	EmDia bool
	// CriticasDoMes are the failed rules that block every payment.
	CriticasDoMes []string
	// CriticasDoProdutor are the failed rules that block only that producer.
	CriticasDoProdutor map[int][]string
}

func (v Verificacao) bloqueio(insumo Insumo) string {
	motivos := slices.Concat(v.CriticasDoMes, v.CriticasDoProdutor[insumo.ProdutorID])
	if insumo.Medias == nil && len(motivos) == 0 {
		motivos = []string{"sem análise válida no mês"}
	}
	return strings.Join(motivos, "; ")
}

func calcular(m mes.Mes, insumo Insumo, tabela preco.Tabela, v Verificacao, agora time.Time) Pagamento {
	p := Pagamento{ProdutorID: insumo.ProdutorID, Mes: m, Versao: 1, Origem: DoOrdenha, Litros: insumo.Litros,
		TabelaVersao: tabela.Versao, Status: Calculado, CalculadoEm: agora, Analises: insumo.Analises}
	if insumo.Medias != nil {
		p.aplicar(tabela.Calcular(*insumo.Medias))
	}
	if p.MotivoBloqueio = v.bloqueio(insumo); p.MotivoBloqueio != "" {
		p.Status = Bloqueado
	}
	return p
}

func (p *Pagamento) aplicar(calculo preco.Calculo) {
	bruto := calculo.Bruto(p.Litros)
	p.Valores = &Valores{PrecoLitro: calculo.PrecoLitro, Bruto: bruto, APagar: bruto}
	p.Componentes = calculo.Componentes
}

// emAberto says whether a new closing can still replace this version.
func (p Pagamento) emAberto() bool { return p.Status == Calculado || p.Status == Bloqueado }

// mesmoResultado avoids a new version when nothing changed.
func (p Pagamento) mesmoResultado(outro Pagamento) bool {
	return p.Status == outro.Status && p.MotivoBloqueio == outro.MotivoBloqueio &&
		p.TabelaVersao == outro.TabelaVersao && p.Litros.Equal(outro.Litros) &&
		slices.Equal(p.Analises, outro.Analises) && p.Valores.iguais(outro.Valores)
}

func (v *Valores) iguais(outro *Valores) bool {
	if v == nil || outro == nil {
		return v == outro
	}
	return v.PrecoLitro.Equal(outro.PrecoLitro) && v.Bruto.Equal(outro.Bruto)
}
