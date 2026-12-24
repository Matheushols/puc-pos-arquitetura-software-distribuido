// Package armazenamento loads the analyses into PostgreSQL in bulk.
package armazenamento

import (
	"context"
	"fmt"
	"strings"
	"time"

	"github.com/jackc/pgx/v5"
	"github.com/jackc/pgx/v5/pgxpool"

	"ordenha/laboratorio-importador/internal/contrato"
)

const exemplosNoErro = 5

// A check returns the barcodes that break it.
type conferencia struct{ motivo, consulta string }

var conferencias = []conferencia{
	{"repetidas no arquivo", `select codigo_barras from recebida group by codigo_barras having count(*) > 1`},
	{"sem amostra registrada", `select codigo_barras from recebida r
		where not exists (select from operacional.amostra a where a.codigo_barras = r.codigo_barras)`},
	{"já importadas", `select codigo_barras from recebida join operacional.analise using (codigo_barras)`},
	{"analisadas antes da coleta", `select codigo_barras from recebida r join operacional.amostra a using (codigo_barras)
		where r.analisada_em < (a.colhida_em at time zone 'America/Sao_Paulo')::date`},
}

// Importacao loads whole files: either every line is recorded or none is.
type Importacao struct {
	Pool  *pgxpool.Pool
	Agora func() time.Time
}

// Importar copies the lines to a temporary table, checks them and records them. It returns how many were recorded.
func (i Importacao) Importar(ctx context.Context, arquivo string, linhas pgx.CopyFromSource) (int64, error) {
	var total int64
	err := pgx.BeginFunc(ctx, i.Pool, func(tx pgx.Tx) error {
		if err := copiar(ctx, tx, linhas); err != nil {
			return err
		}
		for _, c := range conferencias {
			if err := c.conferir(ctx, tx); err != nil {
				return err
			}
		}
		gravadas, err := tx.Exec(ctx, `insert into operacional.analise
			(codigo_barras, analisada_em, gordura_pct, proteina_pct, ccs_mil, cbt_mil, arquivo_origem, importada_em)
			select codigo_barras, analisada_em, gordura_pct, proteina_pct, ccs_mil, cbt_mil, $1, $2 from recebida`,
			arquivo, i.Agora())
		total = gravadas.RowsAffected()
		return err
	})
	return total, err
}

func copiar(ctx context.Context, tx pgx.Tx, linhas pgx.CopyFromSource) error {
	_, err := tx.Exec(ctx, `create temporary table recebida on commit drop as
		select codigo_barras, analisada_em, gordura_pct, proteina_pct, ccs_mil, cbt_mil
		from operacional.analise with no data`)
	if err != nil {
		return err
	}
	copiadas, err := tx.CopyFrom(ctx, pgx.Identifier{"recebida"}, contrato.Colunas, linhas)
	if err == nil && copiadas == 0 {
		return fmt.Errorf("arquivo sem análises")
	}
	return err
}

func (c conferencia) conferir(ctx context.Context, tx pgx.Tx) error {
	linhas, err := tx.Query(ctx, c.consulta+" order by 1")
	if err != nil {
		return err
	}
	codigos, err := pgx.CollectRows(linhas, pgx.RowTo[string])
	if err != nil || len(codigos) == 0 {
		return err
	}
	exemplos := strings.Join(codigos[:min(len(codigos), exemplosNoErro)], ", ")
	return fmt.Errorf("%d análises %s: %s", len(codigos), c.motivo, exemplos)
}
