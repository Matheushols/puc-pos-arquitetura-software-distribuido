// Package bancoteste starts a PostgreSQL with the real migrations, for the integration tests.
package bancoteste

import (
	"context"
	"fmt"
	"os"
	"path/filepath"
	"runtime"
	"sort"
	"testing"
	"time"

	"github.com/jackc/pgx/v5/pgxpool"
	"github.com/testcontainers/testcontainers-go"
	"github.com/testcontainers/testcontainers-go/modules/postgres"
	"github.com/testcontainers/testcontainers-go/wait"
)

const (
	imagem = "postgres:16-alpine" // the same as in docker-compose.yml
	senha  = "teste"
)

// Banco is a running database. Each service connects with its own role, as in production.
type Banco struct {
	container *postgres.PostgresContainer
	admin     *pgxpool.Pool
	endereco  string
}

// Executar starts the database, runs the tests of the package and returns their exit code. The extra files run after the
// migrations.
func Executar(m *testing.M, destino **Banco, extras ...string) int {
	ctx := context.Background()
	b, err := subir(ctx, extras)
	if b != nil {
		defer func() { _ = testcontainers.TerminateContainer(b.container) }()
	}
	if err != nil {
		fmt.Fprintln(os.Stderr, "banco de teste:", err)
		return 1
	}
	defer b.admin.Close()
	*destino = b
	return m.Run()
}

func subir(ctx context.Context, extras []string) (*Banco, error) {
	container, err := postgres.Run(ctx, imagem, postgres.WithDatabase("ordenha"), postgres.WithUsername("admin"),
		postgres.WithPassword(senha), testcontainers.WithWaitStrategy(
			wait.ForLog("database system is ready to accept connections").WithOccurrence(2).WithStartupTimeout(time.Minute)))
	b := &Banco{container: container}
	if err != nil {
		return b, err
	}
	if b.endereco, err = container.PortEndpoint(ctx, "5432/tcp", ""); err != nil {
		return b, err
	}
	if b.admin, err = pgxpool.New(ctx, b.url("admin")); err != nil {
		return b, err
	}
	return b, b.migrar(ctx, extras)
}

func (b *Banco) url(papel string) string {
	return fmt.Sprintf("postgres://%s:%s@%s/ordenha?sslmode=disable", papel, senha, b.endereco)
}

func (b *Banco) migrar(ctx context.Context, extras []string) error {
	_, este, _, _ := runtime.Caller(0)
	raiz := filepath.Join(filepath.Dir(este), "..", "..", "..", "banco")
	arquivos, err := filepath.Glob(filepath.Join(raiz, "migracoes", "*.up.sql"))
	if err != nil {
		return err
	}
	sort.Strings(arquivos)
	for _, extra := range extras {
		arquivos = append(arquivos, filepath.Join(raiz, extra))
	}
	for _, arquivo := range arquivos {
		sql, err := os.ReadFile(arquivo)
		if err != nil {
			return err
		}
		if _, err := b.admin.Exec(ctx, string(sql)); err != nil {
			return fmt.Errorf("%s: %w", filepath.Base(arquivo), err)
		}
	}
	for _, papel := range []string{"coleta", "laboratorio", "transformacao", "qualidade", "pagamento", "catalogo"} {
		if _, err := b.admin.Exec(ctx, fmt.Sprintf("alter role %s login password '%s'", papel, senha)); err != nil {
			return err
		}
	}
	return nil
}

// Pool connects with the role of a service.
func (b *Banco) Pool(t *testing.T, papel string) *pgxpool.Pool {
	t.Helper()
	pool, err := pgxpool.New(context.Background(), b.url(papel))
	if err != nil {
		t.Fatal(err)
	}
	t.Cleanup(pool.Close)
	return pool
}

// SQL runs a statement as administrator, to prepare a scenario.
func (b *Banco) SQL(t *testing.T, sql string, argumentos ...any) {
	t.Helper()
	if _, err := b.admin.Exec(context.Background(), sql, argumentos...); err != nil {
		t.Fatalf("%v\n%s", err, sql)
	}
}

// Valor reads a single value as administrator.
func Valor[T any](t *testing.T, b *Banco, sql string, argumentos ...any) T {
	t.Helper()
	var valor T
	if err := b.admin.QueryRow(context.Background(), sql, argumentos...).Scan(&valor); err != nil {
		t.Fatalf("%v\n%s", err, sql)
	}
	return valor
}
