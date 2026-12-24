package preco

import (
	"os"
	"regexp"
	"testing"

	"github.com/shopspring/decimal"

	"ordenha/comum/dependencias"
)

func d(valor string) decimal.Decimal { return decimal.RequireFromString(valor) }

// vigente reads the real table from its migration, so the tests break if the approved values change.
func vigente(t *testing.T) Tabela {
	t.Helper()
	sql, err := os.ReadFile("../../../../banco/migracoes/0006_preco_2027_01.up.sql")
	if err != nil {
		t.Fatal(err)
	}
	tabela, err := LerTabela("2027-01", regexp.MustCompile(`(?s)\{.*\}`).Find(sql))
	if err != nil {
		t.Fatal(err)
	}
	return tabela
}

func TestComponentes(t *testing.T) {
	tabela := vigente(t)
	casos := []struct {
		nome    string
		avaliar func(decimal.Decimal) (string, decimal.Decimal)
		medida  string
		faixa   string
		valor   string
	}{
		{"T08 gordura", tabela.Gordura.avaliar, "3.71", "2 décimos inteiros acima de 3,50", "0.04"},
		{"gordura na referência", tabela.Gordura.avaliar, "3.50", "0 décimos inteiros acima de 3,50", "0"},
		{"gordura quase um passo abaixo", tabela.Gordura.avaliar, "3.41", "0 décimos inteiros acima de 3,50", "0"},
		{"gordura abaixo", tabela.Gordura.avaliar, "3.25", "2 décimos inteiros abaixo de 3,50", "-0.04"},
		{"T09 proteína", tabela.Proteina.avaliar, "3.235", "1 décimos inteiros acima de 3,10", "0.03"},
		{"proteína no passo exato", tabela.Proteina.avaliar, "3.20", "1 décimos inteiros acima de 3,10", "0.03"},
		{"CCS no limite", tabela.CCS.avaliar, "200.00", "até 200", "0.04"},
		{"CCS entre faixas, para baixo", tabela.CCS.avaliar, "200.40", "até 200", "0.04"},
		{"CCS entre faixas, para cima", tabela.CCS.avaliar, "200.50", "201 a 400", "0.02"},
		{"CCS sem bônus", tabela.CCS.avaliar, "500", "401 a 500", "0"},
		{"CCS com desconto", tabela.CCS.avaliar, "501", "acima de 500", "-0.04"},
		{"CBT com bônus", tabela.CBT.avaliar, "51.96", "até 100", "0.03"},
		{"T10 CBT", tabela.CBT.avaliar, "130.77", "101 a 300", "0"},
		{"CBT com desconto", tabela.CBT.avaliar, "301", "acima de 300", "-0.05"},
	}
	for _, caso := range casos {
		t.Run(caso.nome, func(t *testing.T) {
			faixa, valor := caso.avaliar(d(caso.medida))
			if faixa != caso.faixa || !valor.Equal(d(caso.valor)) {
				t.Fatalf("veio %q %s", faixa, valor)
			}
		})
	}
}

func TestExemploDoSeuGeraldo(t *testing.T) {
	a0305 := Analise{d("3.72"), d("3.25"), d("310"), d("45")}
	a0319 := Analise{d("3.68"), d("3.21"), d("290"), d("380")}
	a0322 := Analise{d("3.70"), d("3.22"), d("300"), d("60")}
	casos := []struct {
		nome        string
		analises    []Analise
		cbt         string
		preco, pago string
	}{
		{"T07 e T11 com a contraprova", []Analise{a0305, a0322}, "51.96", "2.52", "32810.40"},
		{"T12 com a amostra inválida", []Analise{a0305, a0319}, "130.77", "2.49", "32419.80"},
	}
	for _, caso := range casos {
		t.Run(caso.nome, func(t *testing.T) {
			medias, err := MediasDe(caso.analises)
			if err != nil {
				t.Fatal(err)
			}
			calculo := vigente(t).Calcular(medias)
			if !medias.CBT.Equal(d(caso.cbt)) || !calculo.PrecoLitro.Equal(d(caso.preco)) || !calculo.Bruto(d("13020")).Equal(d(caso.pago)) {
				t.Fatalf("CBT %s, %s por litro, R$ %s", medias.CBT, calculo.PrecoLitro, calculo.Bruto(d("13020")))
			}
		})
	}
}

func TestMediaGeometricaNaoPassaDoLimitePorArredondamento(t *testing.T) {
	medias, err := MediasDe([]Analise{{d("3.5"), d("3.1"), d("200"), d("100")}, {d("3.5"), d("3.1"), d("200"), d("100")}})
	if err != nil || !medias.CCS.Equal(d("200")) || !medias.CBT.Equal(d("100")) {
		t.Fatalf("%+v %v", medias, err)
	}
}

func TestTabelaMalformada(t *testing.T) {
	const passo = `{"referencia":"3","passo":"0.1","valorPorPasso":"0.02"}`
	for nome, faixas := range map[string]string{
		"sem faixa aberta": `[{"ate":100,"valor":"0"},{"ate":200,"valor":"0"}]`,
		"fora de ordem":    `[{"ate":200,"valor":"0"},{"ate":100,"valor":"0"},{"valor":"0"}]`,
		"aberta no meio":   `[{"valor":"0"},{"ate":100,"valor":"0"},{"valor":"0"}]`,
		"uma faixa só":     `[{"valor":"0"}]`,
		"nenhuma":          `[]`,
	} {
		regras := `{"precoBase":"2","gordura":` + passo + `,"proteina":` + passo + `,"ccs":` + faixas + `,"cbt":[{"ate":1,"valor":"0"},{"valor":"0"}]}`
		if _, err := LerTabela("x", []byte(regras)); err == nil {
			t.Errorf("%s: aceitou", nome)
		}
	}
}

func TestDominioNaoConheceHTTPNemBanco(t *testing.T) {
	dependencias.Verificar(t, "ordenha/pagamento/internal/preco", "ordenha/pagamento/internal/fechamento",
		"ordenha/pagamento/internal/contestacao")
}
