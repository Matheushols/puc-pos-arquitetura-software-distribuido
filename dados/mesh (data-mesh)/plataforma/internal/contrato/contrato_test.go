package contrato

import (
	"os"
	"path/filepath"
	"slices"
	"strings"
	"testing"
)

const despesa = "../../../dominios/contas-medicas/despesa-assistencial-mensal"

func ler(t *testing.T, arquivo string) string {
	t.Helper()
	conteudo, err := os.ReadFile(filepath.Join(despesa, arquivo))
	if err != nil {
		t.Fatal(err)
	}
	return string(conteudo)
}

// mudar returns the published contract and a copy with the replacements.
func mudar(t *testing.T, trocas ...string) (antigo, novo *Contrato) {
	t.Helper()
	documento := ler(t, "contrato.yaml")
	for i := 0; i < len(trocas); i += 2 {
		if !strings.Contains(documento, trocas[i]) {
			t.Fatalf("o contrato não tem %q", trocas[i])
		}
	}
	antigo, err := Interpretar([]byte(documento))
	if err != nil {
		t.Fatal(err)
	}
	if novo, err = Interpretar([]byte(strings.NewReplacer(trocas...).Replace(documento))); err != nil {
		t.Fatal(err)
	}
	return antigo, novo
}

func TestCompatibilidade(t *testing.T) {
	const campoOpcional = "      - name: observacao\n        logicalType: string\n        description: Texto\n    quality:\n"
	casos := []struct {
		nome      string
		trocas    []string
		exigido   Nivel
		descricao string
	}{
		{"nada mudou", nil, Nenhum, ""},
		{"só a versão", []string{"version: 1.3.0", "version: 1.4.0"}, Nenhum, ""},
		{"T05 campo opcional novo", []string{"    quality:\n", campoOpcional}, Menor, "campo novo opcional: observacao"},
		{"descrição alterada", []string{"Mês do atendimento", "Mês em que o atendimento aconteceu"}, Correcao, "descrição"},
		{"campo removido", []string{"name: competencia_aberta", "name: aberta"}, Maior, "campo removido: competencia_aberta"},
		{"tipo alterado", []string{"logicalType: boolean", "logicalType: string"}, Maior, "tipo alterado: competencia_aberta (boolean → string)"},
		{"qualidade relaxada", []string{"mustBe: 0", "mustBeLessThan: 10"}, Maior, "qualidade relaxada: Nenhum valor negativo (= 0 → < 10)"},
		{"consulta de qualidade trocada", []string{"valor_pago < 0", "valor_pago < -50"}, Maior, "consulta de qualidade alterada"},
		{"SLO alterado", []string{"value: 6", "value: 12"}, Menor, "SLO alterado"},
		{"partição alterada", []string{"        partitioned: true\n", ""}, Maior, "partição alterada: competencia"},
	}
	for _, caso := range casos {
		t.Run(caso.nome, func(t *testing.T) {
			antigo, novo := mudar(t, caso.trocas...)
			c := Comparar(antigo, novo)
			if c.Exigido() != caso.exigido {
				t.Fatalf("exigiu %s, esperava %s: %+v", c.Exigido(), caso.exigido, c.Mudancas)
			}
			if caso.descricao != "" && !slices.ContainsFunc(c.Mudancas, func(m Mudanca) bool { return strings.Contains(m.Descricao, caso.descricao) }) {
				t.Fatalf("faltou %q em %+v", caso.descricao, c.Mudancas)
			}
		})
	}
}

func TestT06RenomearCampo(t *testing.T) {
	antigo, _ := mudar(t)
	novo, err := Interpretar([]byte(ler(t, "exemplos/contrato-renomeado.yaml")))
	if err != nil {
		t.Fatal(err)
	}
	c := Comparar(antigo, novo)
	var descricoes []string
	for _, m := range c.Mudancas {
		descricoes = append(descricoes, m.Descricao)
	}
	if esperado := []string{"campo removido: valor_pago", "campo novo obrigatório: valor_liquido_pago"}; !slices.Equal(descricoes, esperado) {
		t.Fatalf("mudanças: %v", descricoes)
	}
	if c.Suficiente() || c.De.Minima(c.Exigido()).String() != "2.0.0" {
		t.Fatal("uma versão menor não pode anunciar uma mudança incompatível")
	}
	if !c.Afeta([]string{"plano_id", "valor_pago"}) || c.Afeta([]string{"plano_id"}) {
		t.Fatal("só quem usa valor_pago é afetado")
	}
}

func TestSuficiente(t *testing.T) {
	casos := []struct {
		de, para string
		nivel    Nivel
		ok       bool
	}{
		{"1.3.0", "1.3.0", Nenhum, true},
		{"1.3.0", "1.3.0", Correcao, false},
		{"1.3.0", "1.3.1", Menor, false},
		{"1.3.0", "1.4.0", Menor, true},
		{"1.3.0", "2.0.0", Maior, true},
		{"1.3.0", "1.2.9", Nenhum, false},
		{"2.0.0", "1.9.0", Nenhum, false},
	}
	for _, caso := range casos {
		de, _ := LerVersao(caso.de)
		para, _ := LerVersao(caso.para)
		c := Comparacao{De: de, Para: para, Mudancas: []Mudanca{{Nivel: caso.nivel}}}
		if c.Suficiente() != caso.ok {
			t.Errorf("%s → %s com mudança %s: %v", caso.de, caso.para, caso.nivel, c.Suficiente())
		}
	}
}

func TestValidarRecusaContratoMalFormado(t *testing.T) {
	casos := map[string][]string{
		"location 's3://contas/despesa-assistencial-mensal/v1/'": {"/v1/", "/v2/"},
		"id deve ser":          {"id: contas.", "id: financeiro."},
		"logicalType deve":     {"logicalType: number", "logicalType: dinheiro"},
		"um só operador":       {"mustBe: 0", "mustSeemFine: 0"},
		"tipo deve ser":        {"value: agregado", "value: tabela"},
		"inválido ou repetido": {"name: competencia_aberta", "name: plano_id"},
	}
	for esperado, trocas := range casos {
		_, c := mudar(t, trocas...)
		erro := c.Validar("contas-medicas", "contas", "despesa-assistencial-mensal")
		if erro == nil || !strings.Contains(erro.Error(), esperado) {
			t.Errorf("esperava %q, veio %v", esperado, erro)
		}
	}
}

func TestFaixaContem(t *testing.T) {
	dez, zero := 10.0, 0.0
	exata, menor, ate := Verificacao{Igual: &zero}.Faixa(), Verificacao{Menor: &dez}.Faixa(), Verificacao{MenorOuIgual: &dez}.Faixa()
	if !menor.Contem(exata) || exata.Contem(menor) || !ate.Contem(menor) || menor.Contem(ate) {
		t.Fatal("a faixa mais larga contém a mais estreita, e não o contrário")
	}
	if menor.Aceita(10) || !ate.Aceita(10) {
		t.Fatal("a ponta aberta não faz parte da faixa")
	}
}
