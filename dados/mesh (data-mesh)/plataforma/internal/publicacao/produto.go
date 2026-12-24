// Package publicacao takes a product from the contract to the storage: policies, compatibility, build, quality, publication.
package publicacao

import (
	"fmt"
	"os"
	"path/filepath"

	"cuidar/plataforma/internal/analitico"
	"cuidar/plataforma/internal/contrato"
	"cuidar/plataforma/internal/dominio"
)

// Files of a product (section 8.3).
const (
	ArquivoContrato      = "contrato.yaml"
	ArquivoTransformacao = "transformacao.sql"
	// ArquivoApoio is optional: views that the quality rules need.
	ArquivoApoio = "apoio.sql"
)

// Produto is the folder of a product, written by the domain.
type Produto struct {
	Dominio       dominio.Dominio
	Nome          string
	Contrato      *contrato.Contrato
	Transformacao string
	Apoio         string
}

// Abrir reads a product. A contract from another file (--contrato) comes with the SQL beside it, when there is one.
func Abrir(d dominio.Dominio, pasta, arquivoContrato string) (*Produto, error) {
	if arquivoContrato == "" {
		arquivoContrato = ArquivoContrato
	}
	caminho := filepath.Join(pasta, arquivoContrato)
	c, err := contrato.Ler(caminho)
	if err != nil {
		return nil, err
	}
	p := &Produto{Dominio: d, Nome: filepath.Base(filepath.Clean(pasta)), Contrato: c}
	if err := c.Validar(d.Nome, d.Bucket, p.Nome); err != nil {
		return nil, fmt.Errorf("%s não é um contrato válido:\n%w", caminho, err)
	}
	if p.Transformacao, err = lerPrimeiro(filepath.Dir(caminho), pasta, ArquivoTransformacao); err != nil {
		return nil, err
	}
	if p.Apoio, err = lerPrimeiro(filepath.Dir(caminho), pasta, ArquivoApoio); err != nil && !os.IsNotExist(err) {
		return nil, err
	}
	return p, nil
}

func lerPrimeiro(pasta, reserva, nome string) (string, error) {
	conteudo, err := os.ReadFile(filepath.Join(pasta, nome))
	if os.IsNotExist(err) {
		conteudo, err = os.ReadFile(filepath.Join(reserva, nome))
	}
	return string(conteudo), err
}

// LeOrigem tells whether the product reads the source system of the domain.
func (p *Produto) LeOrigem() bool { return analitico.LeOrigem(p.Transformacao + p.Apoio) }

// Local is the address of the major version of the contract.
func (p *Produto) Local() string {
	return contrato.Local(p.Dominio.Bucket, p.Nome, p.Contrato.Versao.Maior)
}
