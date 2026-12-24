// Package modelos creates the folder of a new product, ready to pass the policies.
package modelos

import (
	"embed"
	"fmt"
	"os"
	"path/filepath"
	"regexp"
	"text/template"

	"cuidar/plataforma/internal/dominio"
)

//go:embed novo
var novo embed.FS

var nomeValido = regexp.MustCompile(`^[a-z][a-z0-9-]*$`)

// Criar writes the contract and the transformation of a new product. It never replaces an existing folder.
func Criar(dominios string, d dominio.Dominio, produto string) (pasta string, err error) {
	if !nomeValido.MatchString(produto) {
		return "", fmt.Errorf("o nome do produto '%s' deve ter só minúsculas, números e hífens", produto)
	}
	pasta = filepath.Join(dominios, d.Nome, produto)
	if err := os.MkdirAll(filepath.Dir(pasta), 0o755); err != nil {
		return "", err
	}
	if err := os.Mkdir(pasta, 0o755); err != nil {
		return "", err
	}
	for _, arquivo := range []string{"contrato.yaml", "transformacao.sql"} {
		modelo, err := template.ParseFS(novo, "novo/"+arquivo)
		if err != nil {
			return "", err
		}
		destino, err := os.Create(filepath.Join(pasta, arquivo))
		if err != nil {
			return "", err
		}
		err = modelo.Execute(destino, map[string]any{"Dominio": d, "Produto": produto})
		if fechar := destino.Close(); err == nil {
			err = fechar
		}
		if err != nil {
			return "", err
		}
	}
	return pasta, nil
}
