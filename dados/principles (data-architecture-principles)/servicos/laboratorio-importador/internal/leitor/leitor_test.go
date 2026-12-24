package leitor

import (
	"strings"
	"testing"

	"ordenha/comum/dependencias"
)

const cabecalho = "codigo_barras,analisada_em,gordura_pct,proteina_pct,ccs_mil,cbt_mil\n"

func TestArquivos(t *testing.T) {
	const boa = "A-0305,2027-03-09,3.72,3.25,310,45\n"
	casos := map[string]struct {
		arquivo string
		linhas  int
		erro    string
	}{
		"válido":               {cabecalho + boa + "A-0322,2027-03-25,3.70,3.22,300,60\n", 2, ""},
		"T06 coluna a menos":   {"codigo_barras,analisada_em,gordura_pct,proteina_pct,ccs_mil\n", 0, "colunas fora do contrato"},
		"colunas trocadas":     {"codigo_barras,analisada_em,proteina_pct,gordura_pct,ccs_mil,cbt_mil\n", 0, "colunas fora do contrato"},
		"vazio":                {"", 0, "arquivo vazio"},
		"linha curta":          {cabecalho + boa + "A-0322,2027-03-25\n", 1, "wrong number of fields"},
		"data brasileira":      {cabecalho + "A-0305,09/03/2027,3.72,3.25,310,45\n", 0, "linha 2: analisada_em"},
		"vírgula decimal":      {cabecalho + "A-0305,2027-03-09,\"3,72\",3.25,310,45\n", 0, "gordura_pct"},
		"percentual absurdo":   {cabecalho + "A-0305,2027-03-09,3.72,325,310,45\n", 0, "proteina_pct"},
		"contagem zero":        {cabecalho + "A-0305,2027-03-09,3.72,3.25,310,0\n", 0, "cbt_mil"},
		"contagem quebrada":    {cabecalho + "A-0305,2027-03-09,3.72,3.25,310.5,45\n", 0, "ccs_mil"},
		"código não informado": {cabecalho + ",2027-03-09,3.72,3.25,310,45\n", 0, "codigo_barras"},
	}
	for nome, caso := range casos {
		t.Run(nome, func(t *testing.T) {
			linhas := 0
			leitor, err := Abrir(strings.NewReader(caso.arquivo))
			if err == nil {
				for leitor.Next() {
					linhas++
				}
				err = leitor.Err()
			}
			if linhas != caso.linhas || (err == nil) != (caso.erro == "") || (err != nil && !strings.Contains(err.Error(), caso.erro)) {
				t.Fatalf("leu %d linhas, erro %v", linhas, err)
			}
		})
	}
}

func TestContratoNaoConheceHTTPNemBanco(t *testing.T) {
	dependencias.Verificar(t, "ordenha/laboratorio-importador/internal/contrato", "ordenha/laboratorio-importador/internal/leitor")
}
