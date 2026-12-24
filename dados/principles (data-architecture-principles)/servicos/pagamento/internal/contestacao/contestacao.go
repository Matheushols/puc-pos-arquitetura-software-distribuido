// Package contestacao handles the producer's right to question a payment (RN09).
package contestacao

import (
	"context"
	"errors"
	"strings"
	"time"

	"github.com/google/uuid"

	"ordenha/pagamento/internal/fechamento"
	"ordenha/pagamento/internal/mes"
)

const (
	diasUteisParaResponder = 3
	tamanhoMaximoDoTexto   = 2000
)

// Status is where a contestation is (section 18.3).
type Status string

// The statuses of a contestation. What was decided is in Resultado.
const (
	Aberta     Status = "ABERTA"
	EmAnalise  Status = "EM_ANALISE"
	Respondida Status = "RESPONDIDA"
)

// Resultado is the decision of the analyst.
type Resultado string

// The possible decisions.
const (
	Procedente   Resultado = "PROCEDENTE"
	Improcedente Resultado = "IMPROCEDENTE"
)

// Situations that the caller can understand.
var (
	ErrNaoEncontrada   = errors.New("contestação não encontrada")
	ErrSemPagamento    = errors.New("não há pagamento deste produtor neste mês")
	ErrPagamentoAberto = errors.New("só um pagamento já enviado, e sem outra contestação em aberto, pode ser contestado")
	ErrForaDoPrazo     = errors.New("o prazo para contestar terminou no dia 20 do mês seguinte")
	ErrMotivo          = errors.New("informe o motivo, com até 2000 caracteres")
	ErrResposta        = errors.New("informe a resposta, com até 2000 caracteres, e o resultado PROCEDENTE ou IMPROCEDENTE")
	ErrTransicao       = errors.New("a contestação não está na situação que esta operação pede")
)

// Contestacao is a producer's complaint about a version of a payment.
type Contestacao struct {
	ID               uuid.UUID  `json:"id"`
	ProdutorID       int        `json:"produtorId"`
	Mes              mes.Mes    `json:"mes"`
	VersaoContestada int        `json:"versaoContestada"`
	Motivo           string     `json:"motivo"`
	Status           Status     `json:"status"`
	Resultado        *Resultado `json:"resultado,omitempty"`
	Resposta         *string    `json:"resposta,omitempty"`
	VersaoResultante *int       `json:"versaoResultante,omitempty"`
	AbertaEm         time.Time  `json:"abertaEm"`
	ResponderAte     string     `json:"responderAte"`
	RespondidaEm     *time.Time `json:"respondidaEm,omitempty"`
}

// Sessao is what the contestations need from the storage, inside one transaction.
type Sessao interface {
	fechamento.Sessao
	Contestacao(ctx context.Context, id uuid.UUID) (Contestacao, error)
	Abrir(ctx context.Context, c Contestacao) error
	// Assumir and Responder report false when the contestation is not in the expected status.
	Assumir(ctx context.Context, id uuid.UUID) (bool, error)
	Responder(ctx context.Context, c Contestacao) (bool, error)
	MudarStatus(ctx context.Context, p fechamento.Pagamento, para fechamento.Status) error
}

// Armazem runs a function in a transaction.
type Armazem func(ctx context.Context, operacao func(Sessao) error) error

// Servico opens and answers contestations (RF08).
type Servico struct {
	Armazem Armazem
	Agora   func() time.Time
}

// Abrir records a contestation of the latest version of the payment.
func (s Servico) Abrir(ctx context.Context, produtorID int, m mes.Mes, motivo string) (Contestacao, error) {
	agora := s.Agora()
	if !textoValido(motivo) {
		return Contestacao{}, ErrMotivo
	}
	nova := Contestacao{ID: uuid.New(), ProdutorID: produtorID, Mes: m, Motivo: strings.TrimSpace(motivo), Status: Aberta,
		AbertaEm: agora, ResponderAte: somarDiasUteis(agora, diasUteisParaResponder).Format(time.DateOnly)}
	err := s.Armazem(ctx, func(sessao Sessao) error {
		pagamento, err := ultimo(ctx, sessao, produtorID, m)
		if err != nil {
			return err
		}
		if pagamento.Status != fechamento.Enviado {
			return ErrPagamentoAberto
		}
		if !m.AceitaContestacao(agora) {
			return ErrForaDoPrazo
		}
		nova.VersaoContestada = pagamento.Versao
		if err := sessao.Abrir(ctx, nova); err != nil {
			return err
		}
		return sessao.MudarStatus(ctx, pagamento, fechamento.Contestado)
	})
	return nova, err
}

// Assumir marks that an analyst is on the case.
func (s Servico) Assumir(ctx context.Context, id uuid.UUID) error {
	return s.Armazem(ctx, func(sessao Sessao) error {
		if _, err := sessao.Contestacao(ctx, id); err != nil {
			return err
		}
		return exigir(sessao.Assumir(ctx, id))
	})
}

// Responder closes the contestation. When it is accepted, the payment is calculated again as a new version, and the
// contested one is kept.
func (s Servico) Responder(ctx context.Context, id uuid.UUID, resultado Resultado, resposta string) (respondida Contestacao, err error) {
	if !textoValido(resposta) || (resultado != Procedente && resultado != Improcedente) {
		return Contestacao{}, ErrResposta
	}
	agora := s.Agora()
	err = s.Armazem(ctx, func(sessao Sessao) error {
		if respondida, err = sessao.Contestacao(ctx, id); err != nil {
			return err
		}
		if respondida.Status != EmAnalise {
			return ErrTransicao
		}
		contestado, err := ultimo(ctx, sessao, respondida.ProdutorID, respondida.Mes)
		if err != nil {
			return err
		}
		if resultado == Procedente {
			novo, err := fechamento.Recalcular(ctx, sessao, contestado, agora)
			if err != nil {
				return err
			}
			respondida.VersaoResultante = &novo.Versao
		} else if err := sessao.MudarStatus(ctx, contestado, fechamento.Enviado); err != nil {
			return err
		}
		resposta = strings.TrimSpace(resposta)
		respondida.Status, respondida.Resultado = Respondida, &resultado
		respondida.Resposta, respondida.RespondidaEm = &resposta, &agora
		return exigir(sessao.Responder(ctx, respondida))
	})
	return respondida, err
}

func ultimo(ctx context.Context, sessao Sessao, produtorID int, m mes.Mes) (fechamento.Pagamento, error) {
	ultimos, err := sessao.Ultimos(ctx, m)
	if err != nil {
		return fechamento.Pagamento{}, err
	}
	pagamento, existe := ultimos[produtorID]
	if !existe {
		return fechamento.Pagamento{}, ErrSemPagamento
	}
	return pagamento, nil
}

func exigir(mudou bool, err error) error {
	if err == nil && !mudou {
		return ErrTransicao
	}
	return err
}

func textoValido(texto string) bool {
	return strings.TrimSpace(texto) != "" && len([]rune(texto)) <= tamanhoMaximoDoTexto
}

// somarDiasUteis skips weekends. Holidays are not considered.
func somarDiasUteis(de time.Time, dias int) time.Time {
	for dias > 0 {
		de = de.AddDate(0, 0, 1)
		if de.Weekday() != time.Saturday && de.Weekday() != time.Sunday {
			dias--
		}
	}
	return de
}
