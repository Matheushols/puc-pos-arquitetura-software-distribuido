package analitico

import (
	"errors"
	"fmt"
	"regexp"
	"strings"
)

var (
	chamadaProduto = regexp.MustCompile(`(?i)\bproduto\(\s*'([^']*)'\s*\)`)
	enderecoS3     = regexp.MustCompile(`(?i)s3://`)
	leituraOrigem  = regexp.MustCompile(`(?i)\borigem\.`)
	// Texts and quoted names come first, so that "--" inside them is not taken for a comment.
	textoOuComentario = regexp.MustCompile(`(?s)'[^']*'|"[^"]*"|--[^\n]*|/\*.*?\*/`)
)

func semComentarios(consulta string) string {
	return textoOuComentario.ReplaceAllStringFunc(consulta, func(trecho string) string {
		if trecho[0] == '-' || trecho[0] == '/' {
			return " "
		}
		return trecho
	})
}

// Fonte is where a product is, and the columns that the reader may see.
type Fonte struct {
	Local  string
	Campos []string // nil means all
}

// SQL is the table expression that reads the product.
func (f Fonte) SQL() string {
	campos := "*"
	if f.Campos != nil {
		campos = `"` + strings.Join(f.Campos, `", "`) + `"`
	}
	return fmt.Sprintf("(SELECT %s FROM %s)", campos, LerParquet(f.Local))
}

// LerParquet reads every file under an address. The partition comes from the path and stays a text.
func LerParquet(local string) string {
	return fmt.Sprintf("read_parquet(%s, hive_partitioning = true, hive_types_autocast = false)",
		texto(strings.TrimSuffix(local, "/")+"/**/*.parquet"))
}

// ProdutosLidos lists the products that a query reads with produto('id').
func ProdutosLidos(consulta string) (ids []string) {
	for _, chamada := range chamadaProduto.FindAllStringSubmatch(semComentarios(consulta), -1) {
		ids = append(ids, chamada[1])
	}
	return ids
}

// LeOrigem tells whether the query reads the source system.
func LeOrigem(consulta string) bool { return leituraOrigem.MatchString(semComentarios(consulta)) }

// ResolverProdutos replaces produto('id') by the files of the version that the domain registered.
func ResolverProdutos(consulta string, localizar func(id string) (Fonte, error)) (string, error) {
	consulta = semComentarios(consulta)
	if enderecoS3.MatchString(consulta) {
		return "", errors.New("use produto('dominio.produto') no lugar do endereço s3://: é assim que a linhagem é registrada")
	}
	var erros []error
	resolvida := chamadaProduto.ReplaceAllStringFunc(consulta, func(chamada string) string {
		fonte, err := localizar(chamadaProduto.FindStringSubmatch(chamada)[1])
		if err != nil {
			erros = append(erros, err)
		}
		return fonte.SQL()
	})
	return resolvida, errors.Join(erros...)
}
