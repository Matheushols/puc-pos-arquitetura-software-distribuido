// Package bronze writes the microbatches in the bronze layer, exactly as the messages arrived.
package bronze

import (
	"context"
	"database/sql"
	"database/sql/driver"
	"encoding/json"
	"errors"
	"fmt"
	"strings"

	"github.com/duckdb/duckdb-go/v2"

	"pedal/servicos/comum/lago"
	"pedal/servicos/ingestao/internal/lote"
)

const (
	criarPreparo = `CREATE TEMP TABLE preparo
		(evento_id VARCHAR, topico VARCHAR, payload VARCHAR, recebido_em TIMESTAMPTZ, lote_id VARCHAR)`
	inserir = `INSERT INTO lago.bronze.eventos_brutos
		SELECT evento_id, topico, CAST(payload AS JSON), recebido_em, lote_id FROM temp.preparo`
)

// Bronze is the open lakehouse. It opens again after a failure, because the catalog may have restarted.
type Bronze struct {
	configuracao lago.Configuracao
	db           *sql.DB
}

// Abrir attaches the lakehouse and creates the table on the first start.
func Abrir(ctx context.Context, c lago.Configuracao) (*Bronze, error) {
	b := &Bronze{configuracao: c}
	if err := b.conectar(ctx); err != nil {
		return nil, err
	}
	if err := b.criarTabela(ctx); err != nil {
		return nil, errors.Join(err, b.Fechar())
	}
	return b, nil
}

func (b *Bronze) conectar(ctx context.Context) error {
	if b.db != nil {
		return nil
	}
	db, err := lago.Abrir(ctx, b.configuracao)
	if err != nil {
		return err
	}
	if _, err := db.ExecContext(ctx, criarPreparo); err != nil {
		return errors.Join(err, db.Close())
	}
	b.db = db
	return nil
}

func (b *Bronze) criarTabela(ctx context.Context) error {
	var existe bool
	err := b.db.QueryRowContext(ctx, `SELECT count(*) > 0 FROM information_schema.tables
		WHERE table_catalog = 'lago' AND table_schema = 'bronze' AND table_name = 'eventos_brutos'`).Scan(&existe)
	if err != nil || existe {
		return err
	}
	_, err = b.db.ExecContext(ctx, `BEGIN;
		CREATE SCHEMA IF NOT EXISTS lago.bronze;
		CREATE TABLE lago.bronze.eventos_brutos
			(evento_id VARCHAR, topico VARCHAR, payload JSON, recebido_em TIMESTAMPTZ, lote_id VARCHAR);
		ALTER TABLE lago.bronze.eventos_brutos SET PARTITIONED BY (year(recebido_em), month(recebido_em), day(recebido_em));
		COMMIT;
		CALL lago.set_option('parquet_compression', 'zstd')`)
	return err
}

// Fechar releases the memory.
func (b *Bronze) Fechar() error {
	if b.db == nil {
		return nil
	}
	db := b.db
	b.db = nil
	return db.Close()
}

// Gravar writes the microbatch in one transaction.
func (b *Bronze) Gravar(ctx context.Context, id string, eventos []lote.Evento) error {
	if err := b.conectar(ctx); err != nil {
		return err
	}
	err := b.gravar(ctx, id, eventos)
	if err != nil {
		return errors.Join(err, b.Fechar())
	}
	return nil
}

func (b *Bronze) gravar(ctx context.Context, id string, eventos []lote.Evento) error {
	conexao, err := b.db.Conn(ctx)
	if err != nil {
		return err
	}
	defer func() { _ = conexao.Close() }()
	if _, err := conexao.ExecContext(ctx, "DELETE FROM temp.preparo"); err != nil {
		return err
	}
	if err := conexao.Raw(func(c any) error { return preparar(c.(driver.Conn), id, eventos) }); err != nil {
		return fmt.Errorf("preparar o microlote: %w", err)
	}
	if _, err = conexao.ExecContext(ctx, inserir); err != nil {
		return fmt.Errorf("gravar o microlote: %w", err)
	}
	return nil
}

// preparar puts the rows in memory. The INSERT that follows is the only write in the lakehouse.
func preparar(c driver.Conn, id string, eventos []lote.Evento) error {
	anexador, err := duckdb.NewAppender(c, "temp", "main", "preparo")
	if err != nil {
		return err
	}
	for _, e := range eventos {
		eventoID, payload := interpretar(e.Payload)
		if err := anexador.AppendRow(eventoID, e.Topico, payload, e.RecebidoEm, id); err != nil {
			return errors.Join(err, anexador.Close())
		}
	}
	return anexador.Close()
}

// interpretar never refuses a message: what is not JSON is kept as a JSON string, and the silver layer leaves it out.
func interpretar(payload []byte) (eventoID any, documento string) {
	if !json.Valid(payload) {
		texto, _ := json.Marshal(strings.ToValidUTF8(string(payload), "\uFFFD"))
		return nil, string(texto)
	}
	var campos struct {
		EventoID string `json:"evento_id"`
	}
	if err := json.Unmarshal(payload, &campos); err != nil || campos.EventoID == "" {
		return nil, string(payload)
	}
	return campos.EventoID, string(payload)
}
