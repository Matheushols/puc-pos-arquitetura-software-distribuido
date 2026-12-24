package registro

import (
	"slices"
	"testing"
	"time"

	"cuidar/plataforma/internal/dominio"
)

var dia = time.Date(2027, 4, 20, 9, 0, 0, 0, time.UTC)

func malhaComDuasVersoes() *Malha {
	return &Malha{
		versoes: []Versao{
			{Produto: "contas.despesa", Versao: "1.3.0", Ordem: 1, AprovadaEm: dia.AddDate(0, 0, -8)},
			{Produto: "contas.despesa", Versao: "2.0.0", Ordem: 5, AprovadaEm: dia},
			{Produto: "contas.despesa", Versao: "1.4.0", Ordem: 7, AprovadaEm: dia.AddDate(0, 0, 1)},
		},
		publicacoes: []Publicacao{{Produto: "contas.despesa", Maior: 1, Ordem: 1}, {Produto: "contas.despesa", Maior: 2, Ordem: 5}},
		consumos:    []Consumo{{Produto: "contas.despesa", Dominio: "atuaria", Uso: "atuaria.sinistralidade", Maior: 1, Ordem: 3}},
	}
}

func TestBaseEhDaMesmaVersaoMaiorOuDaAnterior(t *testing.T) {
	m := malhaComDuasVersoes()
	for maior, esperada := range map[int]string{1: "1.4.0", 2: "2.0.0", 3: "2.0.0"} {
		if base, _ := m.Base("contas.despesa", maior); base.Versao != esperada {
			t.Errorf("v%d: comparou com %s", maior, base.Versao)
		}
	}
	if _, existe := m.Base("contas.outro", 1); existe {
		t.Error("produto novo não tem base")
	}
}

func TestAvisosDepoisDoRegistro(t *testing.T) {
	avisos := malhaComDuasVersoes().Avisos("atuaria")
	if len(avisos) != 2 {
		t.Fatalf("avisos: %+v", avisos)
	}
	if prazo := avisos[0].Prazo; !prazo.Equal(time.Date(2027, 6, 19, 9, 0, 0, 0, time.UTC)) {
		t.Errorf("prazo da v1: %s", prazo)
	}
	if !avisos[1].Prazo.IsZero() {
		t.Error("uma versão menor não encerra a que está em uso")
	}
}

func TestVersaoRetiradaSaiDeUso(t *testing.T) {
	m := malhaComDuasVersoes()
	m.retiradas = []Retirada{{Produto: "contas.despesa", Maior: 1}}
	if maiores := m.Maiores("contas.despesa"); !slices.Equal(maiores, []int{2}) {
		t.Fatalf("em uso: %v", maiores)
	}
}

func TestDominioNaoFalaPeloOutro(t *testing.T) {
	m := &Malha{}
	atuaria := dominio.Dominio{Nome: "atuaria", Bucket: "atuaria"}
	fatos := map[string]string{
		"versoes/contas.despesa/9.0.0.json":     `{"produto":"contas.despesa","versao":"9.0.0"}`,
		"publicacoes/contas.despesa/v9/1.json":  `{"produto":"contas.despesa","maior":9}`,
		"retiradas/contas.despesa/v1.json":      `{"produto":"contas.despesa","maior":1}`,
		"consumos/contas.despesa/consulta.json": `{"produto":"contas.despesa","dominio":"prevencao"}`,
	}
	for nome, conteudo := range fatos {
		if err := m.incluir(atuaria, nome, []byte(conteudo)); err != nil {
			t.Fatal(err)
		}
	}
	if len(m.versoes)+len(m.publicacoes)+len(m.retiradas) != 0 {
		t.Fatal("aceitou fatos sobre o produto de outro domínio")
	}
	if m.consumos[0].Dominio != "atuaria" {
		t.Fatal("aceitou um consumo em nome de outro domínio")
	}
}

func TestSoAsPublicacoesRecentes(t *testing.T) {
	var chaves []string
	for _, n := range []string{"1", "2", "3", "4", "5", "6", "7"} {
		chaves = append(chaves, Prefixo+"publicacoes/a.b/v1/"+n+".json")
	}
	chaves = append(chaves, Prefixo+"publicacoes/a.b/v2/1.json", Prefixo+"versoes/a.b/1.0.0.json")
	if recentes := soRecentes(chaves); !slices.Equal(recentes, chaves[2:]) {
		t.Fatalf("leu %v", recentes)
	}
}
