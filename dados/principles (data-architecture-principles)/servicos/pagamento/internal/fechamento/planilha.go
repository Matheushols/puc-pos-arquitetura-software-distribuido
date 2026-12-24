package fechamento

import (
	"context"
	"encoding/csv"
	"errors"
	"fmt"
	"io"
	"slices"
	"strings"
	"time"

	"github.com/shopspring/decimal"

	"ordenha/pagamento/internal/mes"
	"ordenha/pagamento/internal/preco"
)

var colunasDaPlanilha = []string{"produtor_id", "litros", "analises", "preco_litro", "valor_bruto"}

// LinhaPlanilha is a payment made by the old spreadsheet, with the analyses that it used.
type LinhaPlanilha struct {
	ProdutorID int
	Litros     decimal.Decimal
	Analises   []string
	PrecoLitro decimal.Decimal
	Bruto      decimal.Decimal
}

// SessaoPlanilha is what the import needs from the storage.
type SessaoPlanilha interface {
	Sessao
	// AnalisesDoProdutor returns the results of the barcodes that belong to the producer.
	AnalisesDoProdutor(ctx context.Context, produtorID int, codigos []string) ([]preco.Analise, error)
}

// LerPlanilha reads the exported spreadsheet. Barcodes are separated by ";".
func LerPlanilha(origem io.Reader) ([]LinhaPlanilha, error) {
	registros, err := csv.NewReader(origem).ReadAll()
	if err != nil {
		return nil, err
	}
	if len(registros) < 2 || !slices.Equal(registros[0], colunasDaPlanilha) {
		return nil, fmt.Errorf("a planilha deve ter as colunas %s e ao menos uma linha", strings.Join(colunasDaPlanilha, ","))
	}
	linhas := make([]LinhaPlanilha, 0, len(registros)-1)
	for i, r := range registros[1:] {
		var produtor int
		_, errProdutor := fmt.Sscanf(r[0], "%d", &produtor)
		litros, errLitros := decimal.NewFromString(r[1])
		precoLitro, errPreco := decimal.NewFromString(r[3])
		bruto, errBruto := decimal.NewFromString(r[4])
		if err := errors.Join(errProdutor, errLitros, errPreco, errBruto); err != nil {
			return nil, fmt.Errorf("linha %d: %w", i+2, err)
		}
		linhas = append(linhas, LinhaPlanilha{produtor, litros, strings.Split(r[2], ";"), precoLitro, bruto})
	}
	return linhas, nil
}

// ImportarPlanilha records payments already made as version 1, sent. The record is rebuilt from the analyses that the
// spreadsheet used, right or wrong, and must reach the value that was paid.
func ImportarPlanilha(ctx context.Context, sessao SessaoPlanilha, m mes.Mes, linhas []LinhaPlanilha, agora time.Time) error {
	tabela, err := sessao.TabelaVigente(ctx, m)
	if err != nil {
		return err
	}
	ultimos, err := sessao.Ultimos(ctx, m)
	if err != nil {
		return err
	}
	pagamentos := make([]Pagamento, len(linhas))
	for i, linha := range linhas {
		if _, existe := ultimos[linha.ProdutorID]; existe {
			return fmt.Errorf("o produtor %d já tem pagamento em %s", linha.ProdutorID, m)
		}
		if pagamentos[i], err = linha.reconstruir(ctx, sessao, m, tabela, agora); err != nil {
			return fmt.Errorf("produtor %d: %w", linha.ProdutorID, err)
		}
	}
	return sessao.Gravar(ctx, pagamentos)
}

func (l LinhaPlanilha) reconstruir(ctx context.Context, sessao SessaoPlanilha, m mes.Mes, tabela preco.Tabela, agora time.Time) (Pagamento, error) {
	analises, err := sessao.AnalisesDoProdutor(ctx, l.ProdutorID, l.Analises)
	if err != nil {
		return Pagamento{}, err
	}
	if len(analises) != len(l.Analises) {
		return Pagamento{}, fmt.Errorf("a planilha cita %d análises, e %d existem para o produtor", len(l.Analises), len(analises))
	}
	medias, err := preco.MediasDe(analises)
	if err != nil {
		return Pagamento{}, err
	}
	p := Pagamento{ProdutorID: l.ProdutorID, Mes: m, Versao: 1, Origem: DaPlanilha, Litros: l.Litros,
		TabelaVersao: tabela.Versao, Status: Enviado, CalculadoEm: agora, Analises: l.Analises}
	p.aplicar(tabela.Calcular(medias))
	if !p.Valores.PrecoLitro.Equal(l.PrecoLitro) || !p.Valores.Bruto.Equal(l.Bruto) {
		return Pagamento{}, fmt.Errorf("a planilha diz %s por litro e R$ %s, e a tabela dá %s e R$ %s",
			l.PrecoLitro, l.Bruto, p.Valores.PrecoLitro, p.Valores.Bruto)
	}
	return p, nil
}
