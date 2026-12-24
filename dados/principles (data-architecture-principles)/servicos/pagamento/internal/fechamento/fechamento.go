package fechamento

import (
	"context"
	"errors"
	"fmt"
	"time"

	"github.com/shopspring/decimal"

	"ordenha/pagamento/internal/mes"
	"ordenha/pagamento/internal/preco"
)

// Situations that stop an operation and that the caller can solve.
var (
	ErrMesEmAndamento   = errors.New("o mês ainda não terminou")
	ErrSemVerificacao   = errors.New("os dados do mês não foram verificados depois da última transformação: rode o dbt e depois o Soda")
	ErrSemColetas       = errors.New("nenhuma coleta neste mês")
	ErrSemTabela        = errors.New("nenhuma tabela de preço vigente neste mês")
	ErrNadaParaEnviar   = errors.New("nenhum pagamento aprovado para enviar")
	ErrRecalculoIgual   = errors.New("o recálculo dá o mesmo valor: a contestação é improcedente")
	ErrRecalculoBarrado = errors.New("o recálculo está bloqueado por regra crítica de qualidade")
)

// SemConta lists the producers that cannot be paid yet.
type SemConta struct{ Produtores []int }

func (e SemConta) Error() string {
	return fmt.Sprintf("produtores sem conta bancária cadastrada: %v", e.Produtores)
}

// Sessao is what the closing needs from the storage, inside one transaction.
type Sessao interface {
	Verificacao(ctx context.Context, m mes.Mes) (Verificacao, error)
	// TabelaVigente returns ErrSemTabela when there is none.
	TabelaVigente(ctx context.Context, m mes.Mes) (preco.Tabela, error)
	Insumos(ctx context.Context, m mes.Mes) ([]Insumo, error)
	// Ultimos returns the latest version of each producer's payment.
	Ultimos(ctx context.Context, m mes.Mes) (map[int]Pagamento, error)
	Gravar(ctx context.Context, pagamentos []Pagamento) error
	RegistrarFechamento(ctx context.Context, m mes.Mes, agora time.Time, usuario string) error
	Aprovar(ctx context.Context, m mes.Mes) (int, error)
	ProdutoresSemConta(ctx context.Context, m mes.Mes) ([]int, error)
	Enviar(ctx context.Context, m mes.Mes, agora time.Time, usuario string) (Envio, error)
}

// Armazem runs a function in a transaction. Operations on payments never run at the same time.
type Armazem func(ctx context.Context, operacao func(Sessao) error) error

// Resumo tells what a closing did with each payment.
type Resumo struct {
	Mes         mes.Mes         `json:"mes"`
	Calculados  int             `json:"calculados"`
	Bloqueados  int             `json:"bloqueados"`
	Inalterados int             `json:"inalterados"`
	Mantidos    int             `json:"mantidos"`
	Total       decimal.Decimal `json:"totalCalculado"`
}

// Envio is a file of payments for the ERP.
type Envio struct {
	ID         int64           `json:"id"`
	Mes        mes.Mes         `json:"mes"`
	Pagamentos int             `json:"pagamentos"`
	Total      decimal.Decimal `json:"total"`
}

// Servico closes the month, approves it and sends it (RF06).
type Servico struct {
	Armazem Armazem
	Agora   func() time.Time
}

// Fechar calculates the payments of the month. Payments already approved or sent are kept as they are: after that, only
// an accepted contestation creates a new version.
func (s Servico) Fechar(ctx context.Context, m mes.Mes, usuario string) (Resumo, error) {
	agora := s.Agora()
	if !m.Terminou(agora) {
		return Resumo{}, ErrMesEmAndamento
	}
	resumo := Resumo{Mes: m}
	err := s.Armazem(ctx, func(sessao Sessao) error {
		calculados, err := calcularMes(ctx, sessao, m, agora)
		if err != nil {
			return err
		}
		ultimos, err := sessao.Ultimos(ctx, m)
		if err != nil {
			return err
		}
		if err := sessao.Gravar(ctx, resumo.separarNovos(calculados, ultimos)); err != nil {
			return err
		}
		return sessao.RegistrarFechamento(ctx, m, agora, usuario)
	})
	return resumo, err
}

func calcularMes(ctx context.Context, sessao Sessao, m mes.Mes, agora time.Time) ([]Pagamento, error) {
	verificacao, err := sessao.Verificacao(ctx, m)
	if err != nil {
		return nil, err
	}
	if !verificacao.EmDia {
		return nil, ErrSemVerificacao
	}
	tabela, err := sessao.TabelaVigente(ctx, m)
	if err != nil {
		return nil, err
	}
	insumos, err := sessao.Insumos(ctx, m)
	if err != nil {
		return nil, err
	}
	if len(insumos) == 0 {
		return nil, ErrSemColetas
	}
	pagamentos := make([]Pagamento, len(insumos))
	for i, insumo := range insumos {
		pagamentos[i] = calcular(m, insumo, tabela, verificacao, agora)
	}
	return pagamentos, nil
}

func (r *Resumo) separarNovos(calculados []Pagamento, ultimos map[int]Pagamento) []Pagamento {
	var novos []Pagamento
	for _, p := range calculados {
		ultimo, existe := ultimos[p.ProdutorID]
		if existe && !ultimo.emAberto() {
			r.Mantidos++
			continue
		}
		if existe && p.mesmoResultado(ultimo) {
			r.Inalterados++
			continue
		}
		p.Versao = ultimo.Versao + 1
		novos = append(novos, p)
		if p.Status == Bloqueado {
			r.Bloqueados++
			continue
		}
		r.Calculados++
		r.Total = r.Total.Add(p.Valores.Bruto)
	}
	return novos
}

// Aprovar releases the calculated payments of the month. Blocked ones stay behind.
func (s Servico) Aprovar(ctx context.Context, m mes.Mes) (aprovados int, err error) {
	err = s.Armazem(ctx, func(sessao Sessao) error {
		aprovados, err = sessao.Aprovar(ctx, m)
		return err
	})
	return aprovados, err
}

// Enviar groups the approved payments, and the differences of earlier months, into a file for the ERP.
func (s Servico) Enviar(ctx context.Context, m mes.Mes, usuario string) (envio Envio, err error) {
	err = s.Armazem(ctx, func(sessao Sessao) error {
		semConta, err := sessao.ProdutoresSemConta(ctx, m)
		if err != nil {
			return err
		}
		if len(semConta) > 0 {
			return SemConta{semConta}
		}
		if envio, err = sessao.Enviar(ctx, m, s.Agora(), usuario); err == nil && envio.Pagamentos == 0 {
			return ErrNadaParaEnviar
		}
		return err
	})
	return envio, err
}

// Recalcular creates a new version of a payment already sent, worth the difference. It runs inside the transaction of
// the contestation that asked for it.
func Recalcular(ctx context.Context, sessao Sessao, contestado Pagamento, agora time.Time) (Pagamento, error) {
	calculados, err := calcularMes(ctx, sessao, contestado.Mes, agora)
	if err != nil {
		return Pagamento{}, err
	}
	for _, novo := range calculados {
		if novo.ProdutorID != contestado.ProdutorID {
			continue
		}
		if novo.Status == Bloqueado {
			return Pagamento{}, ErrRecalculoBarrado
		}
		if novo.Valores.Bruto.Equal(contestado.Valores.Bruto) {
			return Pagamento{}, ErrRecalculoIgual
		}
		novo.Versao = contestado.Versao + 1
		novo.Status = Recalculado
		novo.Valores.APagar = novo.Valores.Bruto.Sub(contestado.Valores.Bruto)
		return novo, sessao.Gravar(ctx, []Pagamento{novo})
	}
	return Pagamento{}, ErrSemColetas
}
