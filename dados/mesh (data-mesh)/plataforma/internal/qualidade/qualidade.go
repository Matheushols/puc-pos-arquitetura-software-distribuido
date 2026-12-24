// Package qualidade measures the data against the contract before it is published.
package qualidade

import (
	"context"
	"fmt"
	"slices"
	"strings"

	"cuidar/plataforma/internal/analitico"
	"cuidar/plataforma/internal/contrato"
	"cuidar/plataforma/internal/registro"
)

// Tags with a meaning for the platform.
const (
	tagPseudonimizado  = "pseudonimizado"
	tagContagem        = "contagem-pessoas"
	minimoPorGrupo     = 10 // RN07
	prefixoAutomaticas = "plataforma: "
)

var tiposFisicos = map[string][]string{
	"string":    {"VARCHAR"},
	"number":    {"DECIMAL", "DOUBLE", "FLOAT"},
	"integer":   {"TINYINT", "SMALLINT", "INTEGER", "BIGINT", "UINTEGER", "UBIGINT"},
	"boolean":   {"BOOLEAN"},
	"date":      {"DATE"},
	"timestamp": {"TIMESTAMP"},
}

// ConferirEsquema compares the columns with the contract. An undeclared column could leak data, so it is an error too.
func ConferirEsquema(ctx context.Context, m *analitico.Motor, tabela contrato.Tabela) error {
	_, colunas, err := m.Linhas(ctx, fmt.Sprintf("SELECT column_name, column_type FROM (DESCRIBE %s)", tabela.Nome))
	if err != nil {
		return err
	}
	fisicos := map[string]string{}
	for _, coluna := range colunas {
		fisicos[coluna[0]] = coluna[1]
	}
	var problemas []string
	for _, campo := range tabela.Campos {
		fisico, existe := fisicos[campo.Nome]
		delete(fisicos, campo.Nome)
		aceito := slices.ContainsFunc(tiposFisicos[campo.Tipo], func(tipo string) bool { return strings.HasPrefix(fisico, tipo) })
		switch {
		case !existe:
			problemas = append(problemas, "falta o campo "+campo.Nome)
		case !aceito:
			problemas = append(problemas, fmt.Sprintf("o campo %s é %s, e o contrato diz %s", campo.Nome, fisico, campo.Tipo))
		}
	}
	for coluna := range fisicos {
		problemas = append(problemas, "o campo "+coluna+" não está no contrato")
	}
	if len(problemas) > 0 {
		slices.Sort(problemas)
		return fmt.Errorf("o resultado não segue o contrato: %s", strings.Join(problemas, "; "))
	}
	return nil
}

// Medir runs the rules of the platform and the rules of the contract. The table must already exist in DuckDB.
func Medir(ctx context.Context, m *analitico.Motor, tabela contrato.Tabela) ([]registro.Resultado, error) {
	var resultados []registro.Resultado
	for _, v := range append(automaticas(tabela), tabela.Qualidade...) {
		valor, err := m.Numero(ctx, v.Consulta)
		if err != nil {
			return nil, fmt.Errorf("verificação '%s': %w", v.Descricao, err)
		}
		resultados = append(resultados, registro.Resultado{Verificacao: v.Descricao, Esperado: v.Faixa().String(),
			Valor: valor, Aprovada: v.Faixa().Aceita(valor)})
	}
	return resultados, nil
}

// Aprovado tells whether every rule passed.
func Aprovado(resultados []registro.Resultado) bool {
	return !slices.ContainsFunc(resultados, func(r registro.Resultado) bool { return !r.Aprovada })
}

// automaticas are the checks that follow from the contract itself: a domain cannot forget them.
func automaticas(t contrato.Tabela) (verificacoes []contrato.Verificacao) {
	var vazios, chaves []string
	contar := func(descricao, condicao string) {
		verificacoes = append(verificacoes, exigirZero(descricao, fmt.Sprintf("SELECT COUNT(*) FROM %s WHERE %s", t.Nome, condicao)))
	}
	for _, campo := range t.Campos {
		if campo.Obrigatorio {
			vazios = append(vazios, campo.Nome+" IS NULL")
		}
		if campo.Chave {
			chaves = append(chaves, campo.Nome)
		}
		if campo.Nome == "competencia" {
			contar("competencia no formato AAAA-MM", `NOT regexp_full_match(competencia, '\d{4}-(0[1-9]|1[0-2])')`)
		}
		if slices.Contains(campo.Tags, tagPseudonimizado) {
			contar("RN06: "+campo.Nome+" é um pseudônimo", "NOT regexp_full_match(CAST("+campo.Nome+" AS VARCHAR), '[0-9a-f]{64}')")
		}
		if slices.Contains(campo.Tags, tagContagem) {
			contar(fmt.Sprintf("RN07: nenhum grupo com menos de %d pessoas", minimoPorGrupo),
				fmt.Sprintf("%s IS NULL OR %s < %d", campo.Nome, campo.Nome, minimoPorGrupo))
		}
	}
	if len(vazios) > 0 {
		contar("campos obrigatórios preenchidos", strings.Join(vazios, " OR "))
	}
	if len(chaves) > 0 {
		lista := strings.Join(chaves, ", ")
		verificacoes = append(verificacoes, exigirZero("uma linha por "+lista,
			fmt.Sprintf("SELECT COUNT(*) FROM (SELECT 1 FROM %s GROUP BY %s HAVING COUNT(*) > 1)", t.Nome, lista)))
	}
	return verificacoes
}

func exigirZero(descricao, consulta string) contrato.Verificacao {
	zero := 0.0
	return contrato.Verificacao{Descricao: prefixoAutomaticas + descricao, Consulta: consulta, Igual: &zero}
}
