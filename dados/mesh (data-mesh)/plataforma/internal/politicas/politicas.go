// Package politicas evaluates the rules of the governance group with OPA as a library.
package politicas

import (
	"context"
	"encoding/json"
	"errors"
	"fmt"
	"path/filepath"
	"slices"
	"strings"

	"github.com/open-policy-agent/opa/v1/loader"
	"github.com/open-policy-agent/opa/v1/rego"
)

// Violacao is a rule that the contract breaks.
type Violacao struct{ Pacote, Mensagem string }

func (v Violacao) String() string { return v.Pacote + ": " + v.Mensagem }

// Politicas is the folder politicas/ of the governance group.
type Politicas struct{ governanca string }

// Em returns the policies of the given governance folder.
func Em(governanca string) Politicas { return Politicas{governanca} }

func (p Politicas) pasta() string  { return filepath.Join(p.governanca, "politicas") }
func (p Politicas) testes() string { return filepath.Join(p.governanca, "politicas_test") }

// Pacotes lists the policies in force.
func (p Politicas) Pacotes() ([]string, error) {
	carregadas, err := loader.AllRegos([]string{p.pasta()})
	if err != nil {
		return nil, err
	}
	var pacotes []string
	for _, modulo := range carregadas.ParsedModules() {
		pacotes = append(pacotes, strings.TrimPrefix(modulo.Package.Path.String(), "data."))
	}
	if len(pacotes) == 0 {
		return nil, fmt.Errorf("nenhuma política em %s", p.pasta())
	}
	slices.Sort(pacotes)
	return slices.Compact(pacotes), nil
}

// Avaliar runs every policy on the document. An empty folder is an error, not an approval.
func (p Politicas) Avaliar(ctx context.Context, documento map[string]any) ([]Violacao, error) {
	pacotes, err := p.Pacotes()
	if err != nil {
		return nil, err
	}
	entrada, err := comoJSON(documento)
	if err != nil {
		return nil, err
	}
	var violacoes []Violacao
	for _, pacote := range pacotes {
		// StrictBuiltinErrors: a rule that fails to evaluate must not count as approved.
		resultado, err := rego.New(rego.Query("data."+pacote+".deny"), rego.Load([]string{p.pasta()}, nil),
			rego.Input(entrada), rego.StrictBuiltinErrors(true)).Eval(ctx)
		if err != nil {
			return nil, fmt.Errorf("política %s: %w", pacote, err)
		}
		if len(resultado) == 0 {
			return nil, fmt.Errorf("a política %s não define deny", pacote)
		}
		mensagens, ok := resultado[0].Expressions[0].Value.([]any)
		if !ok {
			return nil, errors.New("deny deve ser um conjunto de mensagens em " + pacote)
		}
		for _, mensagem := range mensagens {
			violacoes = append(violacoes, Violacao{pacote, fmt.Sprint(mensagem)})
		}
	}
	return violacoes, nil
}

// comoJSON turns YAML values, such as dates, into the types of the policies.
func comoJSON(documento map[string]any) (entrada any, err error) {
	conteudo, err := json.Marshal(documento)
	if err != nil {
		return nil, err
	}
	return entrada, json.Unmarshal(conteudo, &entrada)
}
