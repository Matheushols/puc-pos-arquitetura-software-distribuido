// Package lago opens the lakehouse with DuckDB inside the process: the catalog in PostgreSQL and the files in the object storage.
package lago

import (
	"context"
	"database/sql"
	"errors"
	"fmt"
	"os"
	"strings"

	// Registers the driver.
	_ "github.com/duckdb/duckdb-go/v2"
)

// Configuracao is where the lakehouse is, and how to enter it.
type Configuracao struct {
	Catalogo, Dados          string
	Endpoint, Chave, Segredo string
	Memoria, PastaExtensoes  string
	SomenteLeitura           bool
}

// DoAmbiente reads the variables of Docker Compose. The password of the catalog goes straight to PostgreSQL, in PGPASSWORD.
func DoAmbiente() (Configuracao, error) {
	c := Configuracao{
		Catalogo: os.Getenv("LAGO_CATALOGO"), Dados: os.Getenv("LAGO_DADOS"),
		Endpoint: os.Getenv("S3_ENDPOINT"), Chave: os.Getenv("S3_CHAVE"), Segredo: os.Getenv("S3_SEGREDO"),
		Memoria: os.Getenv("DUCKDB_MEMORIA_MAX"), PastaExtensoes: os.Getenv("DUCKDB_EXTENSOES"),
	}
	if c.Catalogo == "" || c.Dados == "" {
		return c, errors.New("faltam LAGO_CATALOGO e LAGO_DADOS")
	}
	if c.Memoria == "" {
		c.Memoria = "128MB"
	}
	return c, nil
}

// Abrir starts DuckDB in memory and attaches the lakehouse as "lago". One connection keeps the settings of the session.
func Abrir(ctx context.Context, c Configuracao) (*sql.DB, error) {
	db, err := iniciar(ctx, c.PastaExtensoes)
	if err != nil {
		return nil, err
	}
	for _, comando := range c.comandos() {
		if _, err := db.ExecContext(ctx, comando); err != nil {
			return nil, errors.Join(c.semSegredo(err), db.Close())
		}
	}
	return db, nil
}

// InstalarExtensoes downloads the extensions while the image is built.
func InstalarExtensoes(ctx context.Context) error {
	db, err := iniciar(ctx, os.Getenv("DUCKDB_EXTENSOES"))
	if err != nil {
		return err
	}
	defer func() { _ = db.Close() }()
	_, err = db.ExecContext(ctx, "INSTALL ducklake; INSTALL httpfs; INSTALL postgres")
	return err
}

func iniciar(ctx context.Context, pastaExtensoes string) (*sql.DB, error) {
	db, err := sql.Open("duckdb", "")
	if err != nil {
		return nil, err
	}
	db.SetMaxOpenConns(1)
	if pastaExtensoes == "" {
		return db, nil
	}
	if _, err := db.ExecContext(ctx, "SET extension_directory = "+texto(pastaExtensoes)); err != nil {
		return nil, errors.Join(err, db.Close())
	}
	return db, nil
}

func (c Configuracao) comandos() []string {
	opcoes := "DATA_PATH " + texto(c.Dados) + ", DATA_INLINING_ROW_LIMIT 0"
	if c.SomenteLeitura {
		opcoes += ", READ_ONLY"
	}
	return []string{
		"SET autoinstall_known_extensions = false",
		"SET memory_limit = " + texto(c.Memoria), "SET threads = 2",
		"SET temp_directory = " + texto(os.TempDir()),
		"LOAD ducklake", "LOAD httpfs", "LOAD postgres",
		"SET TimeZone = 'America/Recife'",
		"SET pg_pool_max_connections = 4",
		// The default is 4 attempts of 30 seconds. The microbatch has its own attempts, and the API must answer.
		"SET http_timeout = 5", "SET http_retries = 1",
		fmt.Sprintf("CREATE SECRET armazenamento (TYPE s3, KEY_ID %s, SECRET %s, ENDPOINT %s, URL_STYLE 'path', USE_SSL false)",
			texto(c.Chave), texto(c.Segredo), texto(c.Endpoint)),
		"ATTACH " + texto("ducklake:"+c.Catalogo) + " AS lago (" + opcoes + ")",
		"USE lago",
		"SET lock_configuration = true",
	}
}

func texto(valor string) string { return "'" + strings.ReplaceAll(valor, "'", "''") + "'" }

func (c Configuracao) semSegredo(err error) error {
	if c.Segredo == "" {
		return err
	}
	return errors.New(strings.ReplaceAll(err.Error(), c.Segredo, "<segredo>"))
}
