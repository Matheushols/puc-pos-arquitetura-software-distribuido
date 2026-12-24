// Package contrato reads, validates and compares data contracts in the ODCS standard.
package contrato

import (
	"crypto/sha256"
	"encoding/hex"
	"errors"
	"fmt"
	"os"
	"regexp"
	"slices"

	"gopkg.in/yaml.v3"
)

// StatusAtivo is the only status that can be published.
const StatusAtivo = "active"

// Contrato holds the parts of ODCS v3 that the platform uses. The other fields are accepted and kept in Documento.
type Contrato struct {
	APIVersion string        `yaml:"apiVersion"`
	Kind       string        `yaml:"kind"`
	ID         string        `yaml:"id"`
	Nome       string        `yaml:"name"`
	Versao     Versao        `yaml:"version"`
	Status     string        `yaml:"status"`
	Dominio    string        `yaml:"domain"`
	Descricao  Descricao     `yaml:"description"`
	Equipe     []Membro      `yaml:"team"`
	Servidores []Servidor    `yaml:"servers"`
	Esquema    []Tabela      `yaml:"schema"`
	SLA        []SLA         `yaml:"slaProperties"`
	Adicionais []Propriedade `yaml:"customProperties"`

	// Documento is the file as written by the domain.
	Documento []byte `yaml:"-"`
}

// Descricao says what the product is for.
type Descricao struct {
	Proposito  string `yaml:"purpose"`
	Limitacoes string `yaml:"limitations"`
}

// Membro is a person responsible for the product.
type Membro struct {
	Usuario string `yaml:"username"`
	Papel   string `yaml:"role"`
}

// Servidor is where the product is published.
type Servidor struct {
	Tipo    string `yaml:"type"`
	Local   string `yaml:"location"`
	Formato string `yaml:"format"`
}

// Tabela is the output of the product.
type Tabela struct {
	Nome      string        `yaml:"name"`
	Campos    []Campo       `yaml:"properties"`
	Qualidade []Verificacao `yaml:"quality"`
}

// Campo is a column of the output.
type Campo struct {
	Nome          string   `yaml:"name"`
	Tipo          string   `yaml:"logicalType"`
	Obrigatorio   bool     `yaml:"required"`
	Chave         bool     `yaml:"primaryKey"`
	Particionado  bool     `yaml:"partitioned"`
	Descricao     string   `yaml:"description"`
	Classificacao string   `yaml:"classification"`
	Tags          []string `yaml:"tags"`
}

// SLA is a promise about the service, such as the frequency of the updates.
type SLA struct {
	Propriedade string  `yaml:"property"`
	Valor       float64 `yaml:"value"`
	Unidade     string  `yaml:"unit"`
}

// Propriedade is an extension of ODCS. The mesh uses tipo, classificacao and contemDadoSaude.
type Propriedade struct {
	Nome  string `yaml:"property"`
	Valor any    `yaml:"value"`
}

var (
	tiposLogicos = []string{"string", "number", "integer", "boolean", "date", "timestamp"}
	tiposProduto = []string{"fonte", "agregado", "consumidor"}
	nomeProduto  = regexp.MustCompile(`^[a-z][a-z0-9-]*$`)
	nomeColuna   = regexp.MustCompile(`^[a-z][a-z0-9_]*$`)
)

// Ler reads a contract from a file.
func Ler(caminho string) (*Contrato, error) {
	documento, err := os.ReadFile(caminho)
	if err != nil {
		return nil, err
	}
	c, err := Interpretar(documento)
	if err != nil {
		return nil, fmt.Errorf("%s: %w", caminho, err)
	}
	return c, nil
}

// Interpretar reads a contract from its YAML.
func Interpretar(documento []byte) (*Contrato, error) {
	c := &Contrato{Documento: documento}
	if err := yaml.Unmarshal(documento, c); err != nil {
		return nil, err
	}
	return c, nil
}

// Hash identifies the content of the contract.
func (c *Contrato) Hash() string {
	soma := sha256.Sum256(c.Documento)
	return hex.EncodeToString(soma[:])
}

// Generico returns the document as the policies see it.
func (c *Contrato) Generico() (map[string]any, error) {
	generico := map[string]any{}
	return generico, yaml.Unmarshal(c.Documento, &generico)
}

// Tabela is the single output of the product.
func (c *Contrato) Tabela() Tabela { return c.Esquema[0] }

// NomesDosCampos lists the columns, in the order of the contract.
func (c *Contrato) NomesDosCampos() []string {
	nomes := make([]string, 0, len(c.Tabela().Campos))
	for _, campo := range c.Tabela().Campos {
		nomes = append(nomes, campo.Nome)
	}
	return nomes
}

// Adicional returns the value of an extension property, or an empty string.
func (c *Contrato) Adicional(nome string) string {
	for _, p := range c.Adicionais {
		if p.Nome == nome {
			return fmt.Sprint(p.Valor)
		}
	}
	return ""
}

// Dono is who answers for the product.
func (c *Contrato) Dono() string {
	for _, m := range c.Equipe {
		if m.Papel == "dono" {
			return m.Usuario
		}
	}
	return ""
}

// Local is the address of a version of a product. It never changes inside a major version.
func Local(bucket, produto string, maior int) string {
	return fmt.Sprintf("s3://%s/%s/v%d/", bucket, produto, maior)
}

// Validar checks the format and the address. The rules of the governance group are in the policies.
func (c *Contrato) Validar(dominio, bucket, produto string) error {
	var erros []error
	exigir := func(ok bool, formato string, argumentos ...any) {
		if !ok {
			erros = append(erros, fmt.Errorf(formato, argumentos...))
		}
	}
	exigir(c.Kind == "DataContract", "kind deve ser DataContract")
	exigir(len(c.APIVersion) > 2 && c.APIVersion[:3] == "v3.", "apiVersion deve ser uma versão 3 do ODCS")
	exigir(nomeProduto.MatchString(produto), "o nome do produto '%s' deve ter só minúsculas, números e hífens", produto)
	exigir(c.ID == bucket+"."+produto, "id deve ser '%s.%s'", bucket, produto)
	exigir(c.Dominio == dominio, "domain deve ser '%s'", dominio)
	exigir(c.Versao != Versao{}, "version é obrigatória")
	exigir(slices.Contains([]string{"draft", StatusAtivo, "deprecated"}, c.Status), "status deve ser draft, active ou deprecated")
	exigir(slices.Contains(tiposProduto, c.Adicional("tipo")), "customProperties.tipo deve ser um de %v", tiposProduto)

	local := Local(bucket, produto, c.Versao.Maior)
	exigir(len(c.Servidores) == 1 && c.Servidores[0] == Servidor{Tipo: "s3", Local: local, Formato: "parquet"},
		"servers deve ter um só servidor, do tipo s3, formato parquet e location '%s'", local)

	if len(c.Esquema) != 1 {
		return errors.Join(append(erros, errors.New("schema deve ter uma tabela"))...)
	}
	return errors.Join(append(erros, c.Tabela().validar()...)...)
}

func (t Tabela) validar() (erros []error) {
	if !nomeColuna.MatchString(t.Nome) {
		erros = append(erros, fmt.Errorf("nome de tabela inválido: '%s'", t.Nome))
	}
	if len(t.Campos) == 0 {
		erros = append(erros, errors.New("a tabela não tem campos"))
	}
	vistos := map[string]bool{}
	particoes := 0
	for _, campo := range t.Campos {
		if !nomeColuna.MatchString(campo.Nome) || vistos[campo.Nome] {
			erros = append(erros, fmt.Errorf("campo com nome inválido ou repetido: '%s'", campo.Nome))
		}
		vistos[campo.Nome] = true
		if !slices.Contains(tiposLogicos, campo.Tipo) {
			erros = append(erros, fmt.Errorf("campo '%s': logicalType deve ser um de %v", campo.Nome, tiposLogicos))
		}
		if campo.Particionado {
			particoes++
			if campo.Tipo != "string" || !campo.Obrigatorio {
				erros = append(erros, fmt.Errorf("campo '%s': a partição deve ser um texto obrigatório", campo.Nome))
			}
		}
	}
	if particoes > 1 {
		erros = append(erros, errors.New("só um campo pode ser a partição"))
	}
	descricoes := map[string]bool{}
	for _, v := range t.Qualidade {
		if err := v.validar(); err != nil {
			erros = append(erros, err)
		}
		if descricoes[v.Descricao] {
			erros = append(erros, fmt.Errorf("verificação repetida: '%s'", v.Descricao))
		}
		descricoes[v.Descricao] = true
	}
	return erros
}
