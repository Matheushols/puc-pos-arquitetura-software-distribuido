package coleta

import (
	"context"
	"errors"
	"time"

	"github.com/google/uuid"
)

// Conflicts with what is already recorded.
var (
	ErrAmostraRepetida     = errors.New("código de barras já usado em outra coleta")
	ErrColetaRepetida      = errors.New("já existe uma coleta deste tanque neste instante")
	ErrContraprovaRepetida = errors.New("a amostra indicada já tem contraprova")
)

// Invalida reports the malformed fields of a refused collection.
type Invalida struct{ Campos []ErroCampo }

func (Invalida) Error() string { return "coleta inválida" }

// Amostra is a sample already recorded.
type Amostra struct {
	TanqueID  int
	ColhidaEm time.Time
}

// Repositorio is what the domain needs from the storage. The searches report false when nothing was found.
type Repositorio interface {
	FazendaDoTanque(ctx context.Context, tanqueID int) (int, bool, error)
	Amostra(ctx context.Context, codigo string) (Amostra, bool, error)
	Gravar(ctx context.Context, coleta Registrada) error
}

// Registro receives the collections (RF01, RF03).
type Registro struct {
	Repositorio Repositorio
	Agora       func() time.Time
}

// Registrar validates and records a collection and its sample.
func (r Registro) Registrar(ctx context.Context, nova NovaColeta) (Registrada, error) {
	agora := r.Agora()
	erros := nova.Validar(agora)
	origem, err := r.validarOrigem(ctx, nova)
	if err != nil {
		return Registrada{}, err
	}
	if erros = append(erros, origem...); len(erros) > 0 {
		return Registrada{}, Invalida{erros}
	}
	registrada := Registrada{ID: uuid.New(), Coleta: nova, RecebidaEm: agora}
	return registrada, r.Repositorio.Gravar(ctx, registrada)
}

func (r Registro) validarOrigem(ctx context.Context, nova NovaColeta) ([]ErroCampo, error) {
	fazenda, existe, err := r.Repositorio.FazendaDoTanque(ctx, nova.TanqueID)
	if err != nil {
		return nil, err
	}
	if !existe {
		return []ErroCampo{{"tanqueId", "tanque desconhecido"}}, nil
	}
	if fazenda != nova.FazendaID {
		return []ErroCampo{{"fazendaId", "o tanque não é desta fazenda"}}, nil
	}
	if nova.ContraprovaDe == "" {
		return nil, nil
	}
	original, existe, err := r.Repositorio.Amostra(ctx, nova.ContraprovaDe)
	if err != nil {
		return nil, err
	}
	if !existe || original.TanqueID != nova.TanqueID || !original.ColhidaEm.Before(nova.Instante) {
		return []ErroCampo{{"contraprovaDe", "deve ser uma amostra anterior do mesmo tanque"}}, nil
	}
	return nil, nil
}
