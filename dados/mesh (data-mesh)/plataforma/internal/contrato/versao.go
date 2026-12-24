package contrato

import (
	"fmt"
	"regexp"
	"strconv"
	"strings"

	"gopkg.in/yaml.v3"
)

// Versao is a semantic version of a contract.
type Versao struct{ Maior, Menor, Correcao int }

var formatoVersao = regexp.MustCompile(`^(0|[1-9]\d{0,5})\.(0|[1-9]\d{0,5})\.(0|[1-9]\d{0,5})$`)

// LerVersao reads "1.3.0".
func LerVersao(texto string) (Versao, error) {
	partes := formatoVersao.FindStringSubmatch(texto)
	if partes == nil {
		return Versao{}, fmt.Errorf("versão inválida '%s': use o formato 1.3.0", texto)
	}
	var numeros [3]int
	for i := range numeros {
		numeros[i], _ = strconv.Atoi(partes[i+1])
	}
	return Versao{numeros[0], numeros[1], numeros[2]}, nil
}

// LerMaior reads the major version of an address, such as "v1".
func LerMaior(texto string) (int, error) {
	numero, err := strconv.Atoi(strings.TrimPrefix(texto, "v"))
	if err != nil || numero < 0 {
		return 0, fmt.Errorf("versão maior inválida '%s': use v1", texto)
	}
	return numero, nil
}

func (v Versao) String() string { return fmt.Sprintf("%d.%d.%d", v.Maior, v.Menor, v.Correcao) }

// UnmarshalYAML reads the version of the contract.
func (v *Versao) UnmarshalYAML(no *yaml.Node) (err error) {
	*v, err = LerVersao(no.Value)
	return err
}

// Nivel is the part of the version that a change moves.
type Nivel int

// The levels, from no change to an incompatible one.
const (
	Nenhum Nivel = iota
	Correcao
	Menor
	Maior
)

func (n Nivel) String() string { return [...]string{"nenhuma", "correcao", "menor", "maior"}[n] }

// Salto tells which part of the version moved. ok is false when the version went back.
func Salto(de, para Versao) (nivel Nivel, ok bool) {
	switch {
	case para.Maior != de.Maior:
		return Maior, para.Maior > de.Maior
	case para.Menor != de.Menor:
		return Menor, para.Menor > de.Menor
	case para.Correcao != de.Correcao:
		return Correcao, para.Correcao > de.Correcao
	}
	return Nenhum, true
}

// Minima is the smallest version that announces a change of the given level.
func (v Versao) Minima(nivel Nivel) Versao {
	switch nivel {
	case Maior:
		return Versao{Maior: v.Maior + 1}
	case Menor:
		return Versao{Maior: v.Maior, Menor: v.Menor + 1}
	case Correcao:
		return Versao{Maior: v.Maior, Menor: v.Menor, Correcao: v.Correcao + 1}
	}
	return v
}
