// Package integracao tests the publication against a real SeaweedFS, started as in docker-compose.yml.
package integracao

import (
	"context"
	"errors"
	"os"
	"path/filepath"
	"strings"
	"testing"
	"time"

	"github.com/minio/minio-go/v7"
	"github.com/minio/minio-go/v7/pkg/credentials"
	"github.com/testcontainers/testcontainers-go"
	"github.com/testcontainers/testcontainers-go/wait"

	"cuidar/plataforma/internal/armazenamento"
	"cuidar/plataforma/internal/dominio"
	"cuidar/plataforma/internal/modelos"
	"cuidar/plataforma/internal/permissoes"
	"cuidar/plataforma/internal/politicas"
	"cuidar/plataforma/internal/publicacao"
	"cuidar/plataforma/internal/registro"
	"cuidar/plataforma/internal/relogio"
)

const (
	imagem     = "chrislusf/seaweedfs:4.59" // the same as in docker-compose.yml
	governanca = "../../../governanca"
	arquivo    = "/identidades/s3.json"
)

// malhaTeste is a mesh with a real storage and the domains in a temporary folder.
type malhaTeste struct {
	t         *testing.T
	ctx       context.Context
	container testcontainers.Container
	endereco  string
	dominios  dominio.Dominios
	pasta     string
	hoje      time.Time
}

func credencial(nome string) string { return strings.ToLower(nome) + "-teste" }

func subir(t *testing.T) *malhaTeste {
	t.Helper()
	dominios, err := dominio.Carregar(governanca)
	if err != nil {
		t.Fatal(err)
	}
	m := &malhaTeste{t: t, ctx: context.Background(), dominios: dominios, pasta: t.TempDir(), hoje: time.Date(2027, 4, 12, 0, 0, 0, 0, relogio.Fuso)}
	iniciais, err := permissoes.Gerar(dominios, &registro.Malha{}, credencial)
	if err != nil {
		t.Fatal(err)
	}
	m.container, err = testcontainers.GenericContainer(m.ctx, testcontainers.GenericContainerRequest{Started: true, ContainerRequest: testcontainers.ContainerRequest{
		Image: imagem, Entrypoint: []string{"sh", "/iniciar.sh"}, ExposedPorts: []string{"8333/tcp"},
		Env: map[string]string{"WEED_MASTER_VOLUME_GROWTH_COPY_1": "1"},
		Files: []testcontainers.ContainerFile{
			{Reader: strings.NewReader(string(iniciais)), ContainerFilePath: arquivo, FileMode: 0o600},
			{HostFilePath: "../../../docker/seaweedfs/iniciar.sh", ContainerFilePath: "/iniciar.sh", FileMode: 0o755},
		},
		WaitingFor: wait.ForExec([]string{"sh", "-c", "nc -z 127.0.0.1 8333 && wget -qO- http://127.0.0.1:8888/"}).WithStartupTimeout(time.Minute),
	}})
	testcontainers.CleanupContainer(t, m.container)
	if err != nil {
		t.Fatal(err)
	}
	if m.endereco, err = m.container.PortEndpoint(m.ctx, "8333/tcp", ""); err != nil {
		t.Fatal(err)
	}
	for _, d := range dominios {
		if err := m.armazem("plataforma").GarantirBucket(m.ctx, d.Bucket); err != nil {
			t.Fatal(err)
		}
	}
	return m
}

func (m *malhaTeste) configuracao(identidade string) armazenamento.Configuracao {
	prefixo := strings.ToUpper(identidade) + "_S3_"
	return armazenamento.Configuracao{Host: m.endereco, Regiao: "local", Chave: credencial(prefixo + "CHAVE"), Segredo: credencial(prefixo + "SEGREDO")}
}

func (m *malhaTeste) armazem(identidade string) *armazenamento.Armazem {
	m.t.Helper()
	a, err := armazenamento.Novo(m.configuracao(identidade))
	if err != nil {
		m.t.Fatal(err)
	}
	return a
}

func (m *malhaTeste) servico(nome string) *publicacao.Servico {
	m.t.Helper()
	d, err := m.dominios.PorNome(nome)
	if err != nil {
		m.t.Fatal(err)
	}
	a := m.armazem(d.Bucket)
	return &publicacao.Servico{Dominio: d, Dominios: m.dominios, Politicas: politicas.Em(governanca), Registro: registro.Novo(a, m.dominios),
		Armazem: a, S3: m.configuracao(d.Bucket), Agora: func() relogio.Instante { return relogio.NoDia(m.hoje)() }}
}

// escrever creates the product from the template of the platform and applies the replacements to the contract.
func (m *malhaTeste) escrever(s *publicacao.Servico, produto, sql string, trocas ...string) *publicacao.Produto {
	m.t.Helper()
	pasta := filepath.Join(m.pasta, s.Dominio.Nome, produto)
	if _, err := os.Stat(pasta); err != nil {
		if _, err := modelos.Criar(m.pasta, s.Dominio, produto); err != nil {
			m.t.Fatal(err)
		}
		m.editar(filepath.Join(pasta, "contrato.yaml"), "status: draft", "status: active", "version: 0.1.0", "version: 1.0.0", "/v0/", "/v1/")
	}
	m.editar(filepath.Join(pasta, "contrato.yaml"), trocas...)
	if err := os.WriteFile(filepath.Join(pasta, "transformacao.sql"), []byte(sql), 0o600); err != nil {
		m.t.Fatal(err)
	}
	p, err := publicacao.Abrir(s.Dominio, pasta, "")
	if err != nil {
		m.t.Fatal(err)
	}
	return p
}

func (m *malhaTeste) editar(caminho string, trocas ...string) {
	m.t.Helper()
	conteudo, err := os.ReadFile(caminho)
	if err != nil {
		m.t.Fatal(err)
	}
	for i := 0; i < len(trocas); i += 2 {
		if !strings.Contains(string(conteudo), trocas[i]) {
			m.t.Fatalf("%s não tem %q", caminho, trocas[i])
		}
	}
	if err := os.WriteFile(caminho, []byte(strings.NewReplacer(trocas...).Replace(string(conteudo))), 0o600); err != nil {
		m.t.Fatal(err)
	}
}

func (m *malhaTeste) publicar(s *publicacao.Servico, p *publicacao.Produto) {
	m.t.Helper()
	if _, err := s.Publicar(m.ctx, p); err != nil {
		m.t.Fatal(err)
	}
}

func (m *malhaTeste) recusar(s *publicacao.Servico, p *publicacao.Produto, esperado string) {
	m.t.Helper()
	if _, err := s.Publicar(m.ctx, p); err == nil || !strings.Contains(err.Error(), esperado) {
		m.t.Fatalf("esperava uma recusa com %q, veio: %v", esperado, err)
	}
}

// atualizarPermissoes does what the platform does when a consumer registers.
func (m *malhaTeste) atualizarPermissoes() {
	m.t.Helper()
	malha, err := registro.Novo(m.armazem("plataforma"), m.dominios).Carregar(m.ctx)
	if err != nil {
		m.t.Fatal(err)
	}
	conteudo, err := permissoes.Gerar(m.dominios, malha, credencial)
	if err != nil {
		m.t.Fatal(err)
	}
	if err := m.container.CopyToContainer(m.ctx, conteudo, arquivo, 0o600); err != nil {
		m.t.Fatal(err)
	}
}

// copiar asks the storage to copy an object of another domain to the bucket of the identity.
func (m *malhaTeste) copiar(identidade, bucket, chave string) error {
	m.t.Helper()
	c := m.configuracao(identidade)
	cliente, err := minio.New(c.Host, &minio.Options{Creds: credentials.NewStaticV4(c.Chave, c.Segredo, ""), Region: c.Regiao})
	if err != nil {
		m.t.Fatal(err)
	}
	_, err = cliente.CopyObject(m.ctx, minio.CopyDestOptions{Bucket: identidade, Object: "copia"}, minio.CopySrcOptions{Bucket: bucket, Object: chave})
	return err
}

func (m *malhaTeste) total(s *publicacao.Servico, produto string) string {
	m.t.Helper()
	_, linhas, err := s.Consultar(m.ctx, "SELECT SUM(quantidade) FROM produto('"+produto+"')", "")
	if err != nil {
		m.t.Fatal(err)
	}
	return linhas[0][0]
}

const (
	duasPartes = "SELECT * FROM (VALUES ('A', '2027-02', 1), ('A', '2027-03', 2)) t (plano_id, competencia, quantidade)"
	umaParte   = "SELECT * FROM (VALUES ('A', '2027-03', 5)) t (plano_id, competencia, quantidade)"
)

func TestCicloDeUmProduto(t *testing.T) {
	m := subir(t)
	contas, atuaria := m.servico("contas-medicas"), m.servico("atuaria")
	const id = "contas.atendimentos"

	m.publicar(contas, m.escrever(contas, "atendimentos", duasPartes))
	if total := m.total(contas, id); total != "3" {
		t.Fatalf("total: %s", total)
	}
	// A month that left the data also leaves the storage.
	m.publicar(contas, m.escrever(contas, "atendimentos", umaParte))
	if total := m.total(contas, id); total != "5" {
		t.Fatalf("a partição antiga ficou: %s", total)
	}

	t.Run("o modelo de produto novo publica sem mudanças", func(t *testing.T) {
		modelo, err := os.ReadFile("../modelos/novo/transformacao.sql")
		if err != nil {
			t.Fatal(err)
		}
		m.publicar(contas, m.escrever(contas, "do-modelo", string(modelo)))
	})
	t.Run("T09 valor negativo não é publicado", func(t *testing.T) {
		m.recusar(contas, m.escrever(contas, "atendimentos", strings.Replace(umaParte, "5", "-5", 1)), "Nenhuma quantidade negativa")
		if total := m.total(contas, id); total != "5" {
			t.Fatalf("a publicação recusada mudou os dados: %s", total)
		}
	})
	t.Run("resultado fora do contrato", func(t *testing.T) {
		m.recusar(contas, m.escrever(contas, "atendimentos", strings.Replace(umaParte, "SELECT *", "SELECT *, '123' AS cpf", 1)), "cpf não está no contrato")
		m.recusar(contas, m.escrever(contas, "atendimentos", umaParte+" WHERE false"), "nenhuma linha")
		m.recusar(contas, m.escrever(contas, "atendimentos", umaParte+" UNION ALL "+umaParte), "uma linha por plano_id, competencia")
		m.recusar(contas, m.escrever(contas, "atendimentos", strings.Replace(umaParte, "2027-03", "03-2027", 1)), "formato AAAA-MM")
	})

	t.Run("só o consumidor registrado lê", func(t *testing.T) {
		if _, err := m.armazem("atuaria").Ler(m.ctx, "contas", "atendimentos/v1/competencia=2027-03/parte-0.parquet"); !errors.Is(err, armazenamento.ErrNegado) {
			t.Fatalf("leu sem registro: %v", err)
		}
		consumos, err := atuaria.Consumir(m.ctx, publicacao.PedidoConsumo{Produto: id, Campos: []string{"plano_id", "quantidade"}}, m.pasta)
		if err != nil {
			t.Fatal(err)
		}
		m.atualizarPermissoes()
		if err := atuaria.EsperarAcesso(m.ctx, consumos[0], 20*time.Second); err != nil {
			t.Fatal(err)
		}
		if total := m.total(atuaria, id); total != "5" {
			t.Fatalf("total: %s", total)
		}
		if _, _, err := atuaria.Consultar(m.ctx, "SELECT competencia FROM produto('"+id+"')", ""); err == nil {
			t.Fatal("leu um campo que não registrou")
		}
	})

	t.Run("T12 ninguém escreve no bucket do outro", func(t *testing.T) {
		if err := m.armazem("financeiro").Gravar(m.ctx, "contas", "atendimentos/v1/x.parquet", nil); !errors.Is(err, armazenamento.ErrNegado) {
			t.Fatalf("escreveu: %v", err)
		}
	})

	// The two ways around the permissions that SeaweedFS 3.80 had.
	t.Run("sem atalhos para outro produto", func(t *testing.T) {
		m.publicar(contas, m.escrever(contas, "reservado", umaParte))
		reservado := "reservado/v1/competencia=2027-03/parte-0.parquet"
		if _, err := m.armazem("atuaria").Ler(m.ctx, "contas", reservado); !errors.Is(err, armazenamento.ErrNegado) {
			t.Fatalf("leu o reservado: %v", err)
		}
		if err := m.copiar("atuaria", "contas", reservado); minio.ToErrorResponse(err).Code != minio.AccessDenied {
			t.Fatalf("copiou o reservado: %v", err)
		}
	})

	trocaDeCampo := []string{"name: quantidade", "name: total", "quantidade < 0", "total < 0"}
	novoSQL := strings.Replace(umaParte, "quantidade)", "total)", 1)
	t.Run("T07 incompatível sem versão maior", func(t *testing.T) {
		m.recusar(contas, m.escrever(contas, "atendimentos", novoSQL, append(trocaDeCampo, "version: 1.0.0", "version: 1.1.0")...), "RN09")
	})
	t.Run("T08 v2 ao lado da v1", func(t *testing.T) {
		r, err := contas.Publicar(m.ctx, m.escrever(contas, "atendimentos", novoSQL, "version: 1.1.0", "version: 2.0.0", "/v1/", "/v2/"))
		if err != nil {
			t.Fatal(err)
		}
		if len(r.Avisados) != 1 || r.Avisados[0].Uso != "atuaria.consultas" {
			t.Fatalf("avisados: %+v", r.Avisados)
		}
		if total := m.total(atuaria, id); total != "5" {
			t.Fatalf("a v1 mudou: %s", total)
		}
	})
	t.Run("RN09 retirada", func(t *testing.T) {
		retirar := func(esperado string) {
			t.Helper()
			if err := contas.Retirar(m.ctx, id, 1); err == nil || !strings.Contains(err.Error(), esperado) {
				t.Fatalf("esperava %q, veio %v", esperado, err)
			}
		}
		retirar("60 dias")
		m.hoje = m.hoje.AddDate(0, 0, 61)
		retirar("ainda é usada por atuaria.consultas")
		if _, err := atuaria.Consumir(m.ctx, publicacao.PedidoConsumo{Produto: id}, m.pasta); err != nil {
			t.Fatal(err)
		}
		if err := contas.Retirar(m.ctx, id, 1); err != nil {
			t.Fatal(err)
		}
		if chaves, err := m.armazem("contas").Listar(m.ctx, "contas", "atendimentos/v1/"); err != nil || len(chaves) > 0 {
			t.Fatalf("sobrou: %v %v", chaves, err)
		}
	})
}

// The contracts in the repository, and T01 to T03 on the ones that must be refused.
func TestContratosDoRepositorio(t *testing.T) {
	dominios, err := dominio.Carregar(governanca)
	if err != nil {
		t.Fatal(err)
	}
	const raiz = "../../../dominios"
	contratos, _ := filepath.Glob(raiz + "/*/*/contrato.yaml")
	if len(contratos) != 8 {
		t.Fatalf("esperava 8 produtos: %v", contratos)
	}
	validar := func(contrato, outro string) error {
		pasta := filepath.Dir(contrato)
		d, err := dominios.PorNome(filepath.Base(filepath.Dir(pasta)))
		if err != nil {
			t.Fatal(err)
		}
		p, err := publicacao.Abrir(d, pasta, outro)
		if err != nil {
			t.Fatal(err)
		}
		s := publicacao.Servico{Politicas: politicas.Em(governanca)}
		return s.Validar(context.Background(), p.Contrato)
	}
	for _, contrato := range contratos {
		if err := validar(contrato, ""); err != nil {
			t.Errorf("%s: %v", contrato, err)
		}
	}
	err = validar(raiz+"/prevencao/cronicos-pseudonimizados/contrato.yaml", "exemplos/contrato-sem-pseudonimo.yaml")
	for _, esperado := range []string{"RN05", "RN06: o campo 'beneficiario_id'"} {
		if err == nil || !strings.Contains(err.Error(), esperado) {
			t.Errorf("esperava %q em: %v", esperado, err)
		}
	}
}

func TestModeloNasceValidoESemDonoEhRecusado(t *testing.T) {
	dominios, err := dominio.Carregar(governanca)
	if err != nil {
		t.Fatal(err)
	}
	raiz := t.TempDir()
	pasta, err := modelos.Criar(raiz, dominios[0], "novo-produto")
	if err != nil {
		t.Fatal(err)
	}
	if _, err := modelos.Criar(raiz, dominios[0], "novo-produto"); err == nil {
		t.Fatal("sobrescreveu um produto")
	}
	s := publicacao.Servico{Politicas: politicas.Em(governanca)}
	validar := func() error {
		p, err := publicacao.Abrir(dominios[0], pasta, "")
		if err != nil {
			t.Fatal(err)
		}
		return s.Validar(context.Background(), p.Contrato)
	}
	if err := validar(); err != nil {
		t.Fatal(err)
	}
	m := &malhaTeste{t: t}
	m.editar(filepath.Join(pasta, "contrato.yaml"), "role: dono", "role: engenheiro")
	if err := validar(); err == nil || !strings.Contains(err.Error(), "malha.contrato: RN08") {
		t.Fatalf("T01: %v", err)
	}
}
