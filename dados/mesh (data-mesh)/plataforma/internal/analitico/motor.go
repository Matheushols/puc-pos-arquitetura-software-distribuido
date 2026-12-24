// Package analitico runs SQL with DuckDB inside the process, over the products and the source system of the domain.
package analitico

import (
	"context"
	"crypto/hmac"
	"crypto/sha256"
	"database/sql"
	"database/sql/driver"
	"encoding/hex"
	"errors"
	"fmt"
	"os"
	"strings"
	"time"

	"github.com/duckdb/duckdb-go/v2"

	"cuidar/plataforma/internal/armazenamento"
)

const (
	// memoria leaves room for the rest of the process inside the 512 MB of the container.
	memoria        = "256MB"
	segredoMinimo  = 16
	pastaExtensoes = "DUCKDB_EXTENSOES"
)

// Opcoes is what a command needs besides DuckDB itself.
type Opcoes struct {
	S3 *armazenamento.Configuracao
	// Origem is the address of the source system of the domain. Empty when the SQL does not read it.
	Origem string
	Hoje   time.Time
	// Segredo of the domain and id of the product make the key of pseudonimo().
	Segredo, Produto string
}

// Motor is an open DuckDB.
type Motor struct {
	db      *sql.DB
	ocultar *strings.Replacer
}

// Abrir starts DuckDB in memory. A single connection keeps the views and variables of the session.
func Abrir(ctx context.Context, o Opcoes) (*Motor, error) {
	db, err := sql.Open("duckdb", "")
	if err != nil {
		return nil, err
	}
	db.SetMaxOpenConns(1)
	m := &Motor{db: db, ocultar: ocultador(o)}
	if err := m.preparar(ctx, o); err != nil {
		return nil, errors.Join(err, m.Fechar())
	}
	return m, nil
}

func (m *Motor) preparar(ctx context.Context, o Opcoes) error {
	comandos := []string{
		"SET memory_limit = '" + memoria + "'", "SET threads = 1", "SET preserve_insertion_order = false",
		"SET temp_directory = " + texto(os.TempDir()),
		"SET autoinstall_known_extensions = false",
		"SET TimeZone = 'America/Sao_Paulo'",
		"SET VARIABLE hoje = DATE " + texto(o.Hoje.Format(time.DateOnly)),
	}
	if pasta := os.Getenv(pastaExtensoes); pasta != "" {
		comandos = append(comandos, "SET extension_directory = "+texto(pasta))
	}
	if o.S3 != nil {
		comandos = append(comandos, "LOAD httpfs", fmt.Sprintf(
			"CREATE SECRET armazenamento (TYPE s3, KEY_ID %s, SECRET %s, REGION %s, ENDPOINT %s, URL_STYLE 'path', USE_SSL %t)",
			texto(o.S3.Chave), texto(o.S3.Segredo), texto(o.S3.Regiao), texto(o.S3.Host), o.S3.TLS))
	}
	if o.Origem != "" {
		comandos = append(comandos, "LOAD postgres", "ATTACH "+texto(o.Origem)+" AS origem (TYPE postgres, READ_ONLY)")
	}
	for _, comando := range comandos {
		if err := m.Executar(ctx, comando); err != nil {
			return err
		}
	}
	if err := m.registrarPseudonimo(ctx, o); err != nil {
		return err
	}
	return m.Executar(ctx, "SET lock_configuration = true")
}

// InstalarExtensoes downloads the extensions while the image is built, so that nothing is downloaded when it runs.
func InstalarExtensoes(ctx context.Context) error {
	m, err := Abrir(ctx, Opcoes{Hoje: time.Now()})
	if err != nil {
		return err
	}
	defer func() { _ = m.Fechar() }()
	return errors.Join(m.Executar(ctx, "INSTALL httpfs"), m.Executar(ctx, "INSTALL postgres"))
}

// Fechar releases the memory.
func (m *Motor) Fechar() error { return m.db.Close() }

// Executar runs one or more commands.
func (m *Motor) Executar(ctx context.Context, comandos string) error {
	_, err := m.db.ExecContext(ctx, comandos)
	return m.semSegredos(err)
}

// Numero runs a query that returns one number.
func (m *Motor) Numero(ctx context.Context, consulta string) (float64, error) {
	var valor sql.NullFloat64
	err := m.db.QueryRowContext(ctx, "SELECT CAST(("+Limpar(consulta)+"\n) AS DOUBLE)").Scan(&valor)
	if err == nil && !valor.Valid {
		err = errors.New("a consulta não devolveu um número")
	}
	return valor.Float64, m.semSegredos(err)
}

// Linhas runs a query and returns the names of the columns and every value as text.
func (m *Motor) Linhas(ctx context.Context, consulta string) (colunas []string, linhas [][]string, err error) {
	resultado, err := m.db.QueryContext(ctx, "SELECT CAST(COLUMNS(*) AS VARCHAR) FROM ("+Limpar(consulta)+"\n)")
	if err != nil {
		return nil, nil, m.semSegredos(err)
	}
	defer func() { _ = resultado.Close() }()
	if colunas, err = resultado.Columns(); err != nil {
		return nil, nil, err
	}
	for resultado.Next() {
		valores, destinos := make([]sql.NullString, len(colunas)), make([]any, len(colunas))
		for i := range valores {
			destinos[i] = &valores[i]
		}
		if err := resultado.Scan(destinos...); err != nil {
			return nil, nil, err
		}
		linha := make([]string, len(colunas))
		for i, valor := range valores {
			linha[i] = valor.String
		}
		linhas = append(linhas, linha)
	}
	return colunas, linhas, m.semSegredos(resultado.Err())
}

// Limpar drops the final semicolon, so that a query can go inside another one.
func Limpar(consulta string) string {
	return strings.TrimRight(strings.TrimSpace(consulta), "; \n\t")
}

func texto(valor string) string { return "'" + strings.ReplaceAll(valor, "'", "''") + "'" }

// ocultador removes the credentials from the error messages of DuckDB, which quote the connection address.
func ocultador(o Opcoes) *strings.Replacer {
	var pares []string
	if o.Origem != "" {
		pares = append(pares, o.Origem, "<origem>")
	}
	if o.S3 != nil && o.S3.Segredo != "" {
		pares = append(pares, o.S3.Segredo, "<segredo>")
	}
	return strings.NewReplacer(pares...)
}

func (m *Motor) semSegredos(err error) error {
	if err == nil {
		return nil
	}
	return errors.New(m.ocultar.Replace(err.Error()))
}

// pseudonimo is the SQL function of RN06. The secret stays in Go: it never appears in the SQL of the product.
type pseudonimo struct{ chave []byte }

func (m *Motor) registrarPseudonimo(ctx context.Context, o Opcoes) error {
	var p pseudonimo
	if o.Segredo != "" {
		if len(o.Segredo) < segredoMinimo {
			return fmt.Errorf("PSEUDONIMO_SEGREDO precisa de ao menos %d caracteres", segredoMinimo)
		}
		// One key per product: the same person has different pseudonyms in two products.
		p.chave = assinar([]byte(o.Segredo), o.Produto)
	}
	conexao, err := m.db.Conn(ctx)
	if err != nil {
		return err
	}
	defer func() { _ = conexao.Close() }()
	return duckdb.RegisterScalarUDF(conexao, "pseudonimo", p)
}

func assinar(chave []byte, valor string) []byte {
	h := hmac.New(sha256.New, chave)
	h.Write([]byte(valor))
	return h.Sum(nil)
}

func (p pseudonimo) Config() duckdb.ScalarFuncConfig {
	varchar, _ := duckdb.NewTypeInfo(duckdb.TYPE_VARCHAR)
	return duckdb.ScalarFuncConfig{InputTypeInfos: []duckdb.TypeInfo{varchar}, ResultTypeInfo: varchar}
}

func (p pseudonimo) Executor() duckdb.ScalarFuncExecutor {
	return duckdb.ScalarFuncExecutor{RowExecutor: func(valores []driver.Value) (any, error) {
		if p.chave == nil {
			return nil, errors.New("pseudonimo() precisa de PSEUDONIMO_SEGREDO")
		}
		return hex.EncodeToString(assinar(p.chave, valores[0].(string))), nil
	}}
}
