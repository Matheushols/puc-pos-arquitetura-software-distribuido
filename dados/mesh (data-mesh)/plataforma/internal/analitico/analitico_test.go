package analitico

import (
	"context"
	"errors"
	"os"
	"slices"
	"strings"
	"testing"
	"time"
)

func abrir(t *testing.T, o Opcoes) *Motor {
	t.Helper()
	o.Hoje = time.Date(2027, 4, 12, 0, 0, 0, 0, time.UTC)
	m, err := Abrir(context.Background(), o)
	if err != nil {
		t.Fatal(err)
	}
	t.Cleanup(func() { _ = m.Fechar() })
	return m
}

func valor(t *testing.T, m *Motor, consulta string) string {
	t.Helper()
	_, linhas, err := m.Linhas(context.Background(), consulta)
	if err != nil {
		t.Fatal(err)
	}
	return linhas[0][0]
}

func TestPseudonimoPorProduto(t *testing.T) {
	const consulta = "SELECT pseudonimo('1000042')"
	segredo := strings.Repeat("s", segredoMinimo)
	a := valor(t, abrir(t, Opcoes{Segredo: segredo, Produto: "prevencao.cronicos"}), consulta)
	b := valor(t, abrir(t, Opcoes{Segredo: segredo, Produto: "prevencao.outro"}), consulta)
	if len(a) != 64 || a == b || a != valor(t, abrir(t, Opcoes{Segredo: segredo, Produto: "prevencao.cronicos"}), consulta) {
		t.Fatalf("o pseudônimo deve ser estável num produto e diferente entre produtos: %s %s", a, b)
	}
}

func TestPseudonimoSemSegredo(t *testing.T) {
	if _, _, err := abrir(t, Opcoes{}).Linhas(context.Background(), "SELECT pseudonimo('1')"); err == nil || !strings.Contains(err.Error(), "PSEUDONIMO_SEGREDO") {
		t.Fatalf("erro: %v", err)
	}
	if _, err := Abrir(context.Background(), Opcoes{Segredo: "curto"}); err == nil {
		t.Fatal("aceitou um segredo curto")
	}
}

func TestHoje(t *testing.T) {
	if hoje := valor(t, abrir(t, Opcoes{}), "SELECT getvariable('hoje')"); hoje != "2027-04-12" {
		t.Fatal(hoje)
	}
}

func TestResolverProdutos(t *testing.T) {
	localizar := func(id string) (Fonte, error) {
		if id != "contas.despesa" {
			return Fonte{}, errors.New("sem consumo: " + id)
		}
		return Fonte{Local: "s3://contas/despesa/v1/", Campos: []string{"plano_id", "valor_pago"}}, nil
	}
	sql, err := ResolverProdutos("SELECT * FROM PRODUTO( 'contas.despesa' ) d", localizar)
	if err != nil || !strings.Contains(sql, `SELECT "plano_id", "valor_pago" FROM read_parquet('s3://contas/despesa/v1/**/*.parquet'`) {
		t.Fatal(sql, err)
	}
	if _, err := ResolverProdutos("SELECT * FROM produto('rede.x')", localizar); err == nil {
		t.Fatal("resolveu um produto sem consumo")
	}
	if _, err := ResolverProdutos("SELECT * FROM read_parquet('S3://contas/x')", localizar); err == nil {
		t.Fatal("aceitou um endereço direto, que não deixa linhagem")
	}
}

func TestComentariosNaoSaoLeituras(t *testing.T) {
	modelo, err := os.ReadFile("../modelos/novo/transformacao.sql")
	if err != nil {
		t.Fatal(err)
	}
	if ids := ProdutosLidos(string(modelo)); len(ids) > 0 || LeOrigem(string(modelo)) {
		t.Fatalf("o modelo só cita a origem e os produtos em comentários: %v", ids)
	}
	if ids := ProdutosLidos("SELECT '--' AS x /* produto('a.b') */ FROM produto('c.d')"); !slices.Equal(ids, []string{"c.d"}) {
		t.Fatalf("leu %v", ids)
	}
}

func TestErroNaoMostraSenha(t *testing.T) {
	o := Opcoes{Origem: "postgres://leitura:senha-secreta@127.0.0.1:1/contas", Hoje: time.Now()}
	if _, err := Abrir(context.Background(), o); err == nil || strings.Contains(err.Error(), "senha-secreta") {
		t.Fatalf("erro: %v", err)
	}
}
