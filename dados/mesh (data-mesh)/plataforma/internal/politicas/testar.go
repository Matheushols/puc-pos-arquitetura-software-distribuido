package politicas

import (
	"context"
	"fmt"
	"slices"
	"strings"

	"github.com/open-policy-agent/opa/v1/tester"
)

// Teste is the result of a policy test.
type Teste struct {
	Nome   string
	Passou bool
}

// Testar runs the tests in Rego, like "opa test", and requires at least one for each policy.
func (p Politicas) Testar(ctx context.Context) ([]Teste, error) {
	pacotes, err := p.Pacotes()
	if err != nil {
		return nil, err
	}
	resultados, err := tester.Run(ctx, p.pasta(), p.testes())
	if err != nil {
		return nil, err
	}
	var testes []Teste
	testados := map[string]bool{}
	for _, r := range resultados {
		pacote := strings.TrimPrefix(r.Package, "data.")
		testados[strings.TrimSuffix(pacote, "_test")] = true
		testes = append(testes, Teste{pacote + "." + r.Name, r.Pass()})
	}
	for _, pacote := range pacotes {
		if !testados[pacote] {
			return testes, fmt.Errorf("a política %s não tem testes", pacote)
		}
	}
	if slices.ContainsFunc(testes, func(t Teste) bool { return !t.Passou }) {
		return testes, fmt.Errorf("há testes de políticas reprovados")
	}
	return testes, nil
}
