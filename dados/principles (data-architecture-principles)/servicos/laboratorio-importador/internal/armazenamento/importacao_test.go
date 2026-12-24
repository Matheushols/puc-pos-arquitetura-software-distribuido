package armazenamento

import (
	"context"
	"os"
	"strings"
	"testing"
	"time"

	"ordenha/comum/bancoteste"
	"ordenha/laboratorio-importador/internal/leitor"
)

const (
	cabecalho = "codigo_barras,analisada_em,gordura_pct,proteina_pct,ccs_mil,cbt_mil\n"
	a0305     = "A-0305,2027-03-09,3.72,3.25,310,45\n"
	a0319     = "A-0319,2027-03-23,3.68,3.21,290,380\n"
)

var banco *bancoteste.Banco

func TestMain(m *testing.M) { os.Exit(bancoteste.Executar(m, &banco)) }

func TestArquivoInteiroOuNada(t *testing.T) {
	banco.SQL(t, `insert into operacional.coleta (id, tanque_id, instante, volume_litros, temperatura_c) values
		('00000000-0000-0000-0000-000000000001', 1, '2027-03-05T06:40:00-03:00', 420, 4.1),
		('00000000-0000-0000-0000-000000000002', 1, '2027-03-19T06:40:00-03:00', 420, 9.0)`)
	banco.SQL(t, `insert into operacional.amostra (codigo_barras, coleta_id, colhida_em) values
		('A-0305', '00000000-0000-0000-0000-000000000001', '2027-03-05T06:40:00-03:00'),
		('A-0319', '00000000-0000-0000-0000-000000000002', '2027-03-19T06:40:00-03:00')`)
	importacao := Importacao{Pool: banco.Pool(t, "laboratorio"), Agora: time.Now}

	passos := []struct {
		nome, linhas, erro string
		gravadas           int
	}{
		{"linha malformada no fim", a0305 + "A-0319,2027-03-23,3.68,3.21,290,-1\n", "linha 3", 0},
		{"amostra que não existe", a0305 + "A-0322,2027-03-25,3.70,3.22,300,60\n", "sem amostra registrada: A-0322", 0},
		{"repetida no arquivo", a0305 + a0305, "repetidas no arquivo: A-0305", 0},
		{"analisada antes da coleta", "A-0305,2027-03-04,3.72,3.25,310,45\n", "antes da coleta", 0},
		{"sem linhas", "", "sem análises", 0},
		{"arquivo certo", a0305 + a0319, "", 2},
		{"mesmo arquivo de novo", a0305 + a0319, "já importadas", 2},
	}
	for _, p := range passos {
		linhas, err := leitor.Abrir(strings.NewReader(cabecalho + p.linhas))
		if err != nil {
			t.Fatal(err)
		}
		_, err = importacao.Importar(context.Background(), "rbql.csv", linhas)
		if (err == nil) != (p.erro == "") || (err != nil && !strings.Contains(err.Error(), p.erro)) {
			t.Errorf("%s: erro %v", p.nome, err)
		}
		if total := bancoteste.Valor[int](t, banco, "select count(*)::int from operacional.analise"); total != p.gravadas {
			t.Errorf("%s: esperava %d análises, há %d", p.nome, p.gravadas, total)
		}
	}
}
