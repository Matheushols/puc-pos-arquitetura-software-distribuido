package politicas

import (
	"context"
	"os"
	"path/filepath"
	"testing"
)

func TestT13PoliticasDoRepositorio(t *testing.T) {
	testes, err := Em("../../../governanca").Testar(context.Background())
	if err != nil || len(testes) < 20 {
		t.Fatal(len(testes), err)
	}
}

func escrever(t *testing.T, governanca, arquivo, conteudo string) {
	t.Helper()
	caminho := filepath.Join(governanca, arquivo)
	if err := os.MkdirAll(filepath.Dir(caminho), 0o755); err != nil {
		t.Fatal(err)
	}
	if err := os.WriteFile(caminho, []byte(conteudo), 0o600); err != nil {
		t.Fatal(err)
	}
}

func TestPoliticaSemTesteEhRecusada(t *testing.T) {
	g := t.TempDir()
	escrever(t, g, "politicas/a.rego", "package malha.a\nimport rego.v1\ndeny contains \"x\" if input.y")
	escrever(t, g, "politicas_test/b_test.rego", "package malha.b_test\ntest_ok := true")
	if _, err := Em(g).Testar(context.Background()); err == nil {
		t.Fatal("aprovou uma política sem teste")
	}
}

func TestSemPoliticasNaoAprova(t *testing.T) {
	g := t.TempDir()
	if err := os.Mkdir(filepath.Join(g, "politicas"), 0o755); err != nil {
		t.Fatal(err)
	}
	if _, err := Em(g).Avaliar(context.Background(), map[string]any{}); err == nil {
		t.Fatal("pasta vazia contou como aprovação")
	}
}
