// Package integracao tests the bronze layer with a real catalog and a real storage, started as in docker-compose.yml.
package integracao

import (
	"context"
	"database/sql"
	"fmt"
	"os"
	"strings"
	"testing"
	"time"

	"github.com/testcontainers/testcontainers-go"
	"github.com/testcontainers/testcontainers-go/wait"

	"pedal/servicos/comum/lago"
	"pedal/servicos/ingestao/internal/bronze"
	"pedal/servicos/ingestao/internal/lote"
)

const (
	docker = "../../../../docker/"
	contar = "SELECT count(*) FROM lago.bronze.eventos_brutos"
)

type lagoDeTeste struct {
	t                   *testing.T
	armazenamento       testcontainers.Container
	banco, enderecoDoS3 string
}

func iniciar(t *testing.T, pedido testcontainers.ContainerRequest) (testcontainers.Container, string) {
	t.Helper()
	ctx := context.Background()
	c, err := testcontainers.GenericContainer(ctx, testcontainers.GenericContainerRequest{Started: true, ContainerRequest: pedido})
	testcontainers.CleanupContainer(t, c)
	if err != nil {
		t.Fatal(err)
	}
	endereco, err := c.Endpoint(ctx, "")
	if err != nil {
		t.Fatal(err)
	}
	return c, endereco
}

func subir(t *testing.T) *lagoDeTeste {
	t.Helper()
	l := &lagoDeTeste{t: t}
	_, l.banco = iniciar(t, testcontainers.ContainerRequest{
		Image: "postgres:16-alpine", ExposedPorts: []string{"5432/tcp"},
		Env:        map[string]string{"POSTGRES_DB": "pedal", "POSTGRES_USER": "lago", "POSTGRES_PASSWORD": "teste", "CATALOGO_CONSULTA_PASSWORD": "teste"},
		Files:      []testcontainers.ContainerFile{{HostFilePath: docker + "catalogo/leitura.sh", ContainerFilePath: "/docker-entrypoint-initdb.d/leitura.sh", FileMode: 0o755}},
		WaitingFor: wait.ForExec([]string{"pg_isready", "-h", "127.0.0.1", "-U", "lago"}).WithStartupTimeout(time.Minute),
	})
	credenciais := map[string]string{"WEED_MASTER_VOLUME_GROWTH_COPY_1": "1"}
	for _, servico := range []string{"INGESTAO", "TRANSFORMACAO", "CONSULTA"} {
		credenciais[servico+"_S3_CHAVE"], credenciais[servico+"_S3_SEGREDO"] = strings.ToLower(servico), "segredo-de-teste"
	}
	l.armazenamento, l.enderecoDoS3 = iniciar(t, testcontainers.ContainerRequest{
		Image: "chrislusf/seaweedfs:4.59", Entrypoint: []string{"sh", "/iniciar.sh"}, ExposedPorts: []string{"8333/tcp"}, Env: credenciais,
		Files:      []testcontainers.ContainerFile{{HostFilePath: docker + "seaweedfs/iniciar.sh", ContainerFilePath: "/iniciar.sh", FileMode: 0o755}},
		WaitingFor: wait.ForExec([]string{"sh", "-c", "nc -z 127.0.0.1 8333 && wget -qO- http://127.0.0.1:8888/buckets/entregas/"}).WithStartupTimeout(time.Minute),
	})
	t.Setenv("PGPASSWORD", "teste")
	return l
}

func (l *lagoDeTeste) configuracao(servico string) lago.Configuracao {
	usuario := "lago"
	if servico == "consulta" {
		usuario = "consulta"
	}
	host, porta, _ := strings.Cut(l.banco, ":")
	return lago.Configuracao{
		Catalogo: fmt.Sprintf("postgres:host=%s port=%s dbname=pedal user=%s", host, porta, usuario), Dados: "s3://lago/",
		Endpoint: l.enderecoDoS3, Chave: servico, Segredo: "segredo-de-teste",
		Memoria: "128MB", PastaExtensoes: os.Getenv("DUCKDB_EXTENSOES"), SomenteLeitura: servico == "consulta",
	}
}

func (l *lagoDeTeste) abrir(servico string) *sql.DB {
	l.t.Helper()
	db, err := lago.Abrir(context.Background(), l.configuracao(servico))
	if err != nil {
		l.t.Fatal(err)
	}
	l.t.Cleanup(func() { _ = db.Close() })
	return db
}

func (l *lagoDeTeste) conferir(db *sql.DB, consulta string, esperado int) {
	l.t.Helper()
	var total int
	if err := db.QueryRow(consulta).Scan(&total); err != nil {
		l.t.Fatal(err)
	}
	if total != esperado {
		l.t.Fatalf("%s = %d, esperado %d", consulta, total, esperado)
	}
}

func eventos(quantos int) (lista []lote.Evento) {
	for i := range quantos {
		lista = append(lista, lote.Evento{Topico: "pedal/estacoes/marco-zero/estado", Payload: fmt.Appendf(nil, `{"evento_id":"e%d"}`, i), RecebidoEm: time.Now()})
	}
	return lista
}

func TestBronze(t *testing.T) {
	l, ctx := subir(t), context.Background()
	camada, err := bronze.Abrir(ctx, l.configuracao("ingestao"))
	if err != nil {
		t.Fatal(err)
	}
	defer func() { _ = camada.Fechar() }()
	// Another process, with another DuckDB: the lakehouse is only the catalog and the files.
	outro := l.abrir("transformacao")

	// T01, bronze part: nothing is discarded, not even what is repeated or is not JSON.
	recebidos := append(eventos(2), eventos(1)[0], lote.Evento{Topico: "pedal/estacoes/x/estado", Payload: []byte("lixo"), RecebidoEm: time.Now()})
	if err := camada.Gravar(ctx, "lote-1", recebidos); err != nil {
		t.Fatal(err)
	}
	l.conferir(outro, contar, 4)
	l.conferir(outro, contar+" WHERE payload->>'evento_id' = evento_id", 3)

	t.Run("T12 microlote interrompido no meio não grava nada", func(t *testing.T) {
		pausar(t, l.armazenamento)
		prazo, cancelar := context.WithTimeout(ctx, 3*time.Second)
		defer cancelar()
		if err := camada.Gravar(prazo, "lote-2", eventos(500)); err == nil {
			t.Fatal("gravou sem o armazenamento")
		}
		continuar(t, l.armazenamento)
		l.conferir(outro, contar, 4)
		// The next attempt opens the lakehouse again and writes everything.
		if err := camada.Gravar(ctx, "lote-2", eventos(500)); err != nil {
			t.Fatal(err)
		}
		l.conferir(outro, contar, 504)
	})

	t.Run("cada credencial só alcança a sua camada", func(t *testing.T) {
		if _, err := outro.Exec("CREATE SCHEMA ouro; CREATE TABLE ouro.x AS SELECT 1 AS n"); err != nil {
			t.Fatal(err)
		}
		ingestao, consulta := l.abrir("ingestao"), l.abrir("consulta")
		// Without the read-only mode, who refuses is PostgreSQL.
		insistente := l.configuracao("consulta")
		insistente.SomenteLeitura = false
		semTrava, err := lago.Abrir(ctx, insistente)
		if err != nil {
			t.Fatal(err)
		}
		defer func() { _ = semTrava.Close() }()
		l.conferir(consulta, "SELECT sum(n)::INTEGER FROM ouro.x", 1)
		for nome, tentativa := range map[string]struct {
			db      *sql.DB
			comando string
		}{
			"ingestão lendo o ouro":       {ingestao, "SELECT * FROM ouro.x"},
			"ingestão gravando no ouro":   {ingestao, "INSERT INTO ouro.x VALUES (2)"},
			"consulta lendo o bronze":     {consulta, "SELECT * FROM bronze.eventos_brutos"},
			"consulta gravando no ouro":   {consulta, "INSERT INTO ouro.x VALUES (2)"},
			"consulta mudando o catálogo": {semTrava, "CREATE TABLE ouro.y (n INTEGER)"},
			"consulta gravando arquivo":   {consulta, "COPY (SELECT 1) TO 's3://lago/ouro/x/invasor.parquet'"},
		} {
			_, err := tentativa.db.Exec(tentativa.comando)
			if err == nil {
				t.Errorf("%s: permitido", nome)
				continue
			}
			t.Logf("%s: %.120s", nome, err)
		}
	})
}

// pausar freezes the storage: the connections stay open and nobody answers.
func pausar(t *testing.T, c testcontainers.Container) {
	t.Helper()
	comDocker(t, func(d *testcontainers.DockerClient) error {
		return d.ContainerPause(context.Background(), c.GetContainerID())
	})
}

func continuar(t *testing.T, c testcontainers.Container) {
	t.Helper()
	comDocker(t, func(d *testcontainers.DockerClient) error {
		return d.ContainerUnpause(context.Background(), c.GetContainerID())
	})
}

func comDocker(t *testing.T, fazer func(*testcontainers.DockerClient) error) {
	t.Helper()
	cliente, err := testcontainers.NewDockerClientWithOpts(context.Background())
	if err != nil {
		t.Fatal(err)
	}
	defer func() { _ = cliente.Close() }()
	if err := fazer(cliente); err != nil {
		t.Fatal(err)
	}
}
