// Package armazenamento keeps the collections in PostgreSQL.
package armazenamento

import (
	"context"
	"errors"

	"github.com/jackc/pgx/v5"
	"github.com/jackc/pgx/v5/pgxpool"

	"ordenha/coleta-api/internal/armazenamento/consultas"
	"ordenha/coleta-api/internal/coleta"
	"ordenha/comum/banco"
)

// Repositorio implements coleta.Repositorio.
type Repositorio struct{ Pool *pgxpool.Pool }

// FazendaDoTanque implements coleta.Repositorio.
func (r Repositorio) FazendaDoTanque(ctx context.Context, tanqueID int) (int, bool, error) {
	fazenda, err := consultas.New(r.Pool).FazendaDoTanque(ctx, int32(tanqueID))
	if errors.Is(err, pgx.ErrNoRows) {
		return 0, false, nil
	}
	return int(fazenda), err == nil, err
}

// Amostra implements coleta.Repositorio.
func (r Repositorio) Amostra(ctx context.Context, codigo string) (coleta.Amostra, bool, error) {
	linha, err := consultas.New(r.Pool).Amostra(ctx, codigo)
	if errors.Is(err, pgx.ErrNoRows) {
		return coleta.Amostra{}, false, nil
	}
	return coleta.Amostra{TanqueID: int(linha.TanqueID), ColhidaEm: linha.ColhidaEm}, err == nil, err
}

// Gravar records the collection and its sample in one transaction.
func (r Repositorio) Gravar(ctx context.Context, registrada coleta.Registrada) error {
	err := pgx.BeginFunc(ctx, r.Pool, func(tx pgx.Tx) error { return inserir(ctx, consultas.New(tx), registrada) })
	switch banco.RestricaoViolada(err) {
	case "coleta_unica":
		return coleta.ErrColetaRepetida
	case "amostra_pkey":
		return coleta.ErrAmostraRepetida
	case "contraprova_unica":
		return coleta.ErrContraprovaRepetida
	}
	return err
}

func inserir(ctx context.Context, q *consultas.Queries, registrada coleta.Registrada) error {
	nova := registrada.Coleta
	err := q.InserirColeta(ctx, consultas.InserirColetaParams{
		ID: registrada.ID, TanqueID: int32(nova.TanqueID), Instante: nova.Instante, VolumeLitros: nova.VolumeLitros,
		TemperaturaC: *nova.TemperaturaC, Caminhao: opcional(nova.Caminhao), RecebidaEm: registrada.RecebidaEm,
	})
	if err != nil || nova.CodigoAmostra == "" {
		return err
	}
	return q.InserirAmostra(ctx, consultas.InserirAmostraParams{
		CodigoBarras: nova.CodigoAmostra, ColetaID: registrada.ID,
		ContraprovaDe: opcional(nova.ContraprovaDe), ColhidaEm: nova.Instante,
	})
}

func opcional(texto string) *string {
	if texto == "" {
		return nil
	}
	return &texto
}
