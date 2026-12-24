// Package armazenamento keeps the payments in PostgreSQL.
package armazenamento

import (
	"context"
	"errors"

	"github.com/jackc/pgx/v5"
	"github.com/jackc/pgx/v5/pgconn"
	"github.com/jackc/pgx/v5/pgxpool"

	"ordenha/pagamento/internal/armazenamento/consultas"
	"ordenha/pagamento/internal/fechamento"
)

const (
	tabelaInexistente = "42P01"
	modelosParados    = "lock table analitico.int_amostras_validadas, analitico.fct_volume_mensal, analitico.fct_qualidade_mensal in access share mode"
	umaOperacaoPorVez = "lock table operacional.trava_pagamento in exclusive mode"
)

// Armazem opens transactions and answers simple readings.
type Armazem struct{ pool *pgxpool.Pool }

// Novo creates the storage.
func Novo(pool *pgxpool.Pool) Armazem { return Armazem{pool} }

func (a Armazem) consultas() *consultas.Queries { return consultas.New(a.pool) }

// EmTransacao runs an operation on payments. The locks come first because a repeatable read transaction only takes its
// snapshot at the first query: it sees everything the previous operation did, and dbt cannot swap a model halfway.
func (a Armazem) EmTransacao(ctx context.Context, operacao func(*Sessao) error) error {
	return pgx.BeginTxFunc(ctx, a.pool, pgx.TxOptions{IsoLevel: pgx.RepeatableRead}, func(tx pgx.Tx) error {
		if _, err := tx.Exec(ctx, umaOperacaoPorVez); err != nil {
			return err
		}
		if _, err := tx.Exec(ctx, modelosParados); err != nil {
			return semModelos(err)
		}
		return operacao(&Sessao{consultas.New(tx)})
	})
}

func semModelos(err error) error {
	var pg *pgconn.PgError
	if errors.As(err, &pg) && pg.Code == tabelaInexistente {
		return fechamento.ErrSemVerificacao
	}
	return err
}

func semLinhas(err error) bool { return errors.Is(err, pgx.ErrNoRows) }
