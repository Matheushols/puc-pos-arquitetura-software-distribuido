package main

import (
	"fmt"
	"slices"
	"strings"
)

// argumentos accepts the options before or after the positional arguments, unlike the flag package.
type argumentos struct {
	posicionais []string
	opcoes      map[string]string
}

func lerArgumentos(args []string, posicionais int, aceitas []string) (argumentos, error) {
	a := argumentos{opcoes: map[string]string{}}
	for i := 0; i < len(args); i++ {
		nome, ehOpcao := strings.CutPrefix(args[i], "--")
		if !ehOpcao {
			a.posicionais = append(a.posicionais, args[i])
			continue
		}
		nome, valor, junto := strings.Cut(nome, "=")
		if !slices.Contains(aceitas, nome) {
			return a, fmt.Errorf("opção desconhecida: --%s", nome)
		}
		if !junto {
			if i++; i == len(args) {
				return a, fmt.Errorf("falta o valor de --%s", nome)
			}
			valor = args[i]
		}
		a.opcoes[nome] = valor
	}
	if len(a.posicionais) != posicionais {
		return a, fmt.Errorf("esperava %d argumento(s), e vieram %d", posicionais, len(a.posicionais))
	}
	return a, nil
}
