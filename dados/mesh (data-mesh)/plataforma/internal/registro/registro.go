// Package registro keeps the metadata of the mesh: versions, publications, consumers and retirements.
//
// Each fact is a JSON object under _registro/ in the bucket of the domain that states it. Only that domain can write there,
// so no domain can publish in the name of another, and two commands at the same time never overwrite each other.
package registro

import (
	"context"
	"encoding/json"
	"fmt"
	"path"
	"slices"
	"strings"
	"time"

	"cuidar/plataforma/internal/armazenamento"
	"cuidar/plataforma/internal/contrato"
	"cuidar/plataforma/internal/dominio"
)

// Prefixo is the folder of the registry in every bucket. Every domain can read it.
const Prefixo = "_registro/"

// publicacoesRecentes limits how much history each command reads.
const publicacoesRecentes = 5

// Versao is a contract that was published.
type Versao struct {
	Produto    string    `json:"produto"`
	Versao     string    `json:"versao"`
	Contrato   string    `json:"contrato"`
	Hash       string    `json:"hash"`
	Mudancas   []string  `json:"mudancas"`
	AprovadaEm time.Time `json:"aprovadaEm"`
	Ordem      int64     `json:"ordem"`
}

// Resultado is a measured quality rule.
type Resultado struct {
	Verificacao string  `json:"verificacao"`
	Esperado    string  `json:"esperado"`
	Valor       float64 `json:"valor"`
	Aprovada    bool    `json:"aprovada"`
}

// Entrada is a product read by another one: the lineage between products.
type Entrada struct {
	Produto string `json:"produto"`
	Maior   int    `json:"maior"`
}

// Publicacao is a delivery of data.
type Publicacao struct {
	Produto      string      `json:"produto"`
	Versao       string      `json:"versaoContrato"`
	Maior        int         `json:"maior"`
	Caminho      string      `json:"caminho"`
	Linhas       int64       `json:"linhas"`
	PublicadoPor string      `json:"publicadoPor"`
	Politicas    []string    `json:"politicasAprovadas"`
	Verificacoes []Resultado `json:"verificacoes"`
	Entradas     []Entrada   `json:"entradas"`
	PublicadaEm  time.Time   `json:"publicadaEm"`
	Ordem        int64       `json:"ordem"`
}

// Consumo is a consumer of a product.
type Consumo struct {
	Produto string `json:"produto"`
	Dominio string `json:"dominio"`
	// Uso is the product or the report that needs the data.
	Uso          string    `json:"uso"`
	Proposito    string    `json:"proposito"`
	Campos       []string  `json:"campos"`
	Maior        int       `json:"maior"`
	RegistradoEm time.Time `json:"registradoEm"`
	Ordem        int64     `json:"ordem"`
}

// Retirada ends a major version.
type Retirada struct {
	Produto    string    `json:"produto"`
	Maior      int       `json:"maior"`
	RetiradaEm time.Time `json:"retiradaEm"`
}

// Registro reads and writes the metadata with the credential of one domain.
type Registro struct {
	armazem  *armazenamento.Armazem
	dominios dominio.Dominios
}

// Novo returns the registry of the mesh.
func Novo(armazem *armazenamento.Armazem, dominios dominio.Dominios) *Registro {
	return &Registro{armazem, dominios}
}

func bucketDe(produto string) string {
	bucket, _, _ := strings.Cut(produto, ".")
	return bucket
}

// GravarVersao records a contract.
func (r *Registro) GravarVersao(ctx context.Context, v Versao) error {
	return r.gravar(ctx, bucketDe(v.Produto), path.Join("versoes", v.Produto, v.Versao+".json"), v)
}

// GravarPublicacao records a delivery. The name keeps the listing in chronological order.
func (r *Registro) GravarPublicacao(ctx context.Context, p Publicacao) error {
	return r.gravar(ctx, bucketDe(p.Produto), path.Join("publicacoes", p.Produto, fmt.Sprintf("v%d", p.Maior), fmt.Sprintf("%020d.json", p.Ordem)), p)
}

// GravarConsumo records a consumer in the bucket of the consumer. Registering again replaces the previous record.
func (r *Registro) GravarConsumo(ctx context.Context, bucketDoConsumidor string, c Consumo) error {
	return r.gravar(ctx, bucketDoConsumidor, path.Join("consumos", c.Produto, c.Uso+".json"), c)
}

// GravarRetirada records the end of a major version.
func (r *Registro) GravarRetirada(ctx context.Context, t Retirada) error {
	return r.gravar(ctx, bucketDe(t.Produto), path.Join("retiradas", t.Produto, fmt.Sprintf("v%d.json", t.Maior)), t)
}

func (r *Registro) gravar(ctx context.Context, bucket, nome string, fato any) error {
	conteudo, err := json.MarshalIndent(fato, "", "  ")
	if err != nil {
		return err
	}
	return r.armazem.Gravar(ctx, bucket, Prefixo+nome, conteudo)
}

// Carregar reads the registry of every domain.
func (r *Registro) Carregar(ctx context.Context) (*Malha, error) {
	m := &Malha{}
	for _, d := range r.dominios {
		chaves, err := r.armazem.Listar(ctx, d.Bucket, Prefixo)
		if err != nil {
			return nil, err
		}
		for _, chave := range soRecentes(chaves) {
			conteudo, err := r.armazem.Ler(ctx, d.Bucket, chave)
			if err != nil {
				return nil, err
			}
			if err := m.incluir(d, strings.TrimPrefix(chave, Prefixo), conteudo); err != nil {
				return nil, fmt.Errorf("s3://%s/%s: %w", d.Bucket, chave, err)
			}
		}
	}
	m.ordenar()
	return m, nil
}

// soRecentes drops the old publications: the keys come in chronological order inside each folder.
func soRecentes(chaves []string) (escolhidas []string) {
	for i, chave := range chaves {
		futura := i + publicacoesRecentes
		if strings.HasPrefix(chave, Prefixo+"publicacoes/") && futura < len(chaves) && path.Dir(chaves[futura]) == path.Dir(chave) {
			continue
		}
		escolhidas = append(escolhidas, chave)
	}
	return escolhidas
}

// incluir ignores facts that a domain states about the products of another.
func (m *Malha) incluir(d dominio.Dominio, nome string, conteudo []byte) error {
	tipo, _, _ := strings.Cut(nome, "/")
	switch tipo {
	case "versoes":
		return acrescentar(conteudo, &m.versoes, func(v *Versao) bool { return bucketDe(v.Produto) == d.Bucket })
	case "publicacoes":
		return acrescentar(conteudo, &m.publicacoes, func(p *Publicacao) bool { return bucketDe(p.Produto) == d.Bucket })
	case "retiradas":
		return acrescentar(conteudo, &m.retiradas, func(t *Retirada) bool { return bucketDe(t.Produto) == d.Bucket })
	case "consumos":
		return acrescentar(conteudo, &m.consumos, func(c *Consumo) bool { c.Dominio = d.Nome; return true })
	}
	return nil
}

func acrescentar[T any](conteudo []byte, lista *[]T, aceitar func(*T) bool) error {
	var fato T
	if err := json.Unmarshal(conteudo, &fato); err != nil {
		return err
	}
	if aceitar(&fato) {
		*lista = append(*lista, fato)
	}
	return nil
}

func (m *Malha) ordenar() {
	slices.SortFunc(m.versoes, func(a, b Versao) int { return int(min(1, max(-1, a.Ordem-b.Ordem))) })
	slices.SortFunc(m.publicacoes, func(a, b Publicacao) int { return int(min(1, max(-1, a.Ordem-b.Ordem))) })
	slices.SortFunc(m.consumos, func(a, b Consumo) int { return strings.Compare(a.Produto+a.Uso, b.Produto+b.Uso) })
}

// Contrato reads the contract of a recorded version.
func (v Versao) LerContrato() (*contrato.Contrato, error) {
	return contrato.Interpretar([]byte(v.Contrato))
}

func (v Versao) numero() contrato.Versao {
	numero, _ := contrato.LerVersao(v.Versao)
	return numero
}
