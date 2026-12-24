// Package dominio reads the domains of the mesh, a decision of the governance group (governanca/dominios.yaml).
package dominio

import (
	"fmt"
	"os"
	"path/filepath"
	"regexp"
	"strings"

	"gopkg.in/yaml.v3"
)

// Dominio is a business area that owns its data.
type Dominio struct {
	Nome string `yaml:"nome"` // as in the contracts, and the name of its folder
	// Bucket is also the prefix of the product ids and the name of the storage identity.
	Bucket string `yaml:"bucket"`
	Dono   string `yaml:"dono"`
}

// Dominios is every domain of the mesh.
type Dominios []Dominio

var nomeValido = regexp.MustCompile(`^[a-z][a-z0-9-]{2,40}$`)

// Carregar reads the file of the governance group.
func Carregar(governanca string) (Dominios, error) {
	conteudo, err := os.ReadFile(filepath.Join(governanca, "dominios.yaml"))
	if err != nil {
		return nil, err
	}
	var arquivo struct {
		Dominios Dominios `yaml:"dominios"`
	}
	if err := yaml.Unmarshal(conteudo, &arquivo); err != nil {
		return nil, fmt.Errorf("dominios.yaml: %w", err)
	}
	for _, d := range arquivo.Dominios {
		if !nomeValido.MatchString(d.Nome) || !nomeValido.MatchString(d.Bucket) || d.Dono == "" {
			return nil, fmt.Errorf("dominios.yaml: domínio inválido ou sem dono: %+v", d)
		}
	}
	if len(arquivo.Dominios) == 0 {
		return nil, fmt.Errorf("dominios.yaml: nenhum domínio")
	}
	return arquivo.Dominios, nil
}

// PorNome finds the domain with the given name.
func (ds Dominios) PorNome(nome string) (Dominio, error) {
	for _, d := range ds {
		if d.Nome == nome {
			return d, nil
		}
	}
	return Dominio{}, fmt.Errorf("'%s' não é um domínio da malha (governanca/dominios.yaml)", nome)
}

// DoProduto finds the domain that owns a product, by the prefix of its id.
func (ds Dominios) DoProduto(id string) (Dominio, error) {
	bucket, _, _ := strings.Cut(id, ".")
	for _, d := range ds {
		if d.Bucket == bucket {
			return d, nil
		}
	}
	return Dominio{}, fmt.Errorf("o produto '%s' não é de nenhum domínio da malha", id)
}
