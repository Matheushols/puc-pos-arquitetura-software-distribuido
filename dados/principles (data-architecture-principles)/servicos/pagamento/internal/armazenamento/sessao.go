package armazenamento

import (
	"context"
	"fmt"
	"slices"
	"time"

	"github.com/google/uuid"
	"github.com/shopspring/decimal"

	"ordenha/pagamento/internal/armazenamento/consultas"
	"ordenha/pagamento/internal/contestacao"
	"ordenha/pagamento/internal/fechamento"
	"ordenha/pagamento/internal/mes"
	"ordenha/pagamento/internal/preco"
)

// Sessao is an open transaction. It implements the sessions of the closing, the spreadsheet and the contestations.
type Sessao struct{ q *consultas.Queries }

// Verificacao implements fechamento.Sessao.
func (s *Sessao) Verificacao(ctx context.Context, m mes.Mes) (fechamento.Verificacao, error) {
	transformacao, err := s.q.UltimaTransformacao(ctx)
	if semLinhas(err) {
		return fechamento.Verificacao{}, nil
	}
	if err != nil {
		return fechamento.Verificacao{}, err
	}
	execucao, err := s.q.UltimaExecucao(ctx, string(m))
	if semLinhas(err) {
		return fechamento.Verificacao{}, nil
	}
	if err != nil {
		return fechamento.Verificacao{}, err
	}
	if !transformacao.Sucesso || transformacao.TerminadaEm == nil || execucao.IniciadaEm.Before(*transformacao.TerminadaEm) {
		return fechamento.Verificacao{}, nil
	}
	return s.criticas(ctx, execucao.ID)
}

func (s *Sessao) criticas(ctx context.Context, execucao int64) (fechamento.Verificacao, error) {
	v := fechamento.Verificacao{EmDia: true, CriticasDoProdutor: map[int][]string{}}
	resultados, err := s.q.Resultados(ctx, execucao)
	if err != nil {
		return v, err
	}
	for _, r := range resultados {
		// A critical rule that could not run says nothing about which producers are fine, so it blocks everyone.
		if r.Critica && (r.Situacao == "ERRO" || (r.Situacao == "REPROVADA" && r.Escopo == "MES")) {
			v.CriticasDoMes = append(v.CriticasDoMes, r.Regra)
		}
	}
	reprovados, err := s.q.ProdutoresReprovados(ctx, execucao)
	for _, r := range reprovados {
		v.CriticasDoProdutor[int(r.ProdutorID)] = append(v.CriticasDoProdutor[int(r.ProdutorID)], r.Regra)
	}
	return v, err
}

// TabelaVigente implements fechamento.Sessao.
func (s *Sessao) TabelaVigente(ctx context.Context, m mes.Mes) (preco.Tabela, error) {
	tabela, err := s.q.TabelaVigente(ctx, m.Inicio())
	if semLinhas(err) {
		return preco.Tabela{}, fechamento.ErrSemTabela
	}
	if err != nil {
		return preco.Tabela{}, err
	}
	return preco.LerTabela(tabela.Versao, tabela.Regras)
}

// Insumos implements fechamento.Sessao.
func (s *Sessao) Insumos(ctx context.Context, m mes.Mes) ([]fechamento.Insumo, error) {
	amostras, err := s.q.AmostrasUsadas(ctx, string(m))
	if err != nil {
		return nil, err
	}
	usadas := map[int32][]string{}
	for _, a := range amostras {
		usadas[a.ProdutorID] = append(usadas[a.ProdutorID], a.CodigoBarras)
	}
	linhas, err := s.q.Insumos(ctx, string(m))
	insumos := make([]fechamento.Insumo, len(linhas))
	for i, l := range linhas {
		insumos[i] = fechamento.Insumo{ProdutorID: int(l.ProdutorID), Litros: l.Litros.Round(2), Analises: usadas[l.ProdutorID]}
		if l.GorduraMedia != nil {
			insumos[i].Medias = &preco.Medias{Gordura: *l.GorduraMedia, Proteina: *l.ProteinaMedia, CCS: *l.CcsGeometrica, CBT: *l.CbtGeometrica}
		}
	}
	return insumos, err
}

// Ultimos implements fechamento.Sessao.
func (s *Sessao) Ultimos(ctx context.Context, m mes.Mes) (map[int]fechamento.Pagamento, error) {
	linhas, err := s.q.UltimosPagamentos(ctx, string(m))
	if err != nil {
		return nil, err
	}
	analises, err := s.q.AnalisesDosPagamentos(ctx, string(m))
	if err != nil {
		return nil, err
	}
	type versao struct{ produtor, numero int32 }
	usadas := map[versao][]string{}
	for _, a := range analises {
		v := versao{a.ProdutorID, a.VersaoCalculo}
		usadas[v] = append(usadas[v], a.CodigoBarras)
	}
	ultimos := make(map[int]fechamento.Pagamento, len(linhas))
	for _, l := range linhas {
		p := pagamento(l)
		p.Analises = usadas[versao{l.ProdutorID, l.VersaoCalculo}]
		ultimos[p.ProdutorID] = p
	}
	return ultimos, nil
}

func pagamento(l consultas.OperacionalPagamento) fechamento.Pagamento {
	p := fechamento.Pagamento{ProdutorID: int(l.ProdutorID), Mes: mes.Mes(l.Mes), Versao: int(l.VersaoCalculo),
		Origem: fechamento.Origem(l.Origem), Litros: l.Litros, TabelaVersao: l.TabelaVersao,
		Status: fechamento.Status(l.Status), CalculadoEm: l.CalculadoEm}
	if l.MotivoBloqueio != nil {
		p.MotivoBloqueio = *l.MotivoBloqueio
	}
	if l.ValorBruto != nil {
		p.Valores = &fechamento.Valores{PrecoLitro: *l.PrecoLitro, Bruto: *l.ValorBruto, APagar: *l.ValorAPagar}
	}
	return p
}

// Gravar implements fechamento.Sessao. COPY keeps it fast with thousands of producers.
func (s *Sessao) Gravar(ctx context.Context, pagamentos []fechamento.Pagamento) error {
	var linhas []consultas.InserirPagamentosParams
	var componentes []consultas.InserirComponentesParams
	var analises []consultas.InserirAnalisesUsadasParams
	for _, p := range pagamentos {
		produtor, versao := int32(p.ProdutorID), int32(p.Versao)
		linhas = append(linhas, linha(p))
		for _, c := range p.Componentes {
			componentes = append(componentes, consultas.InserirComponentesParams{ProdutorID: produtor, Mes: string(p.Mes),
				VersaoCalculo: versao, Componente: c.Nome, ValorMedido: c.ValorMedido, Faixa: c.Faixa, ValorPorLitro: c.ValorPorLitro})
		}
		for _, codigo := range p.Analises {
			analises = append(analises, consultas.InserirAnalisesUsadasParams{ProdutorID: produtor, Mes: string(p.Mes),
				VersaoCalculo: versao, CodigoBarras: codigo})
		}
	}
	if _, err := s.q.InserirPagamentos(ctx, linhas); err != nil {
		return err
	}
	if _, err := s.q.InserirComponentes(ctx, componentes); err != nil {
		return err
	}
	_, err := s.q.InserirAnalisesUsadas(ctx, analises)
	return err
}

func linha(p fechamento.Pagamento) consultas.InserirPagamentosParams {
	l := consultas.InserirPagamentosParams{ProdutorID: int32(p.ProdutorID), Mes: string(p.Mes), VersaoCalculo: int32(p.Versao),
		Origem: string(p.Origem), Litros: p.Litros, TabelaVersao: p.TabelaVersao, Status: string(p.Status), CalculadoEm: p.CalculadoEm}
	if p.Valores != nil {
		l.PrecoLitro, l.ValorBruto, l.ValorAPagar = &p.Valores.PrecoLitro, &p.Valores.Bruto, &p.Valores.APagar
	}
	if p.MotivoBloqueio != "" {
		l.MotivoBloqueio = &p.MotivoBloqueio
	}
	return l
}

// RegistrarFechamento implements fechamento.Sessao.
func (s *Sessao) RegistrarFechamento(ctx context.Context, m mes.Mes, agora time.Time, usuario string) error {
	return s.q.InserirFechamento(ctx, consultas.InserirFechamentoParams{Mes: string(m), ExecutadoEm: agora, ExecutadoPor: usuario})
}

// Aprovar implements fechamento.Sessao.
func (s *Sessao) Aprovar(ctx context.Context, m mes.Mes) (int, error) {
	total, err := s.q.AprovarPagamentos(ctx, string(m))
	return int(total), err
}

// ProdutoresSemConta implements fechamento.Sessao.
func (s *Sessao) ProdutoresSemConta(ctx context.Context, m mes.Mes) ([]int, error) {
	ids, err := s.q.ProdutoresSemConta(ctx, string(m))
	produtores := make([]int, len(ids))
	for i, id := range ids {
		produtores[i] = int(id)
	}
	return produtores, err
}

// Enviar implements fechamento.Sessao.
func (s *Sessao) Enviar(ctx context.Context, m mes.Mes, agora time.Time, usuario string) (fechamento.Envio, error) {
	id, err := s.q.InserirEnvio(ctx, consultas.InserirEnvioParams{Mes: string(m), CriadoEm: agora, CriadoPor: usuario})
	if err != nil {
		return fechamento.Envio{}, err
	}
	valores, err := s.q.EnviarPagamentos(ctx, consultas.EnviarPagamentosParams{EnvioID: &id, Mes: string(m)})
	envio := fechamento.Envio{ID: id, Mes: m, Pagamentos: len(valores), Total: decimal.Zero}
	for _, valor := range valores {
		envio.Total = envio.Total.Add(*valor)
	}
	return envio, err
}

// AnalisesDoProdutor implements fechamento.SessaoPlanilha.
func (s *Sessao) AnalisesDoProdutor(ctx context.Context, produtorID int, codigos []string) ([]preco.Analise, error) {
	linhas, err := s.q.AnalisesParaPlanilha(ctx, codigos)
	if err != nil {
		return nil, err
	}
	linhas = slices.DeleteFunc(linhas, func(l consultas.AnalisesParaPlanilhaRow) bool { return int(l.ProdutorID) != produtorID })
	analises := make([]preco.Analise, len(linhas))
	for i, l := range linhas {
		analises[i] = preco.Analise{Gordura: l.GorduraPct, Proteina: l.ProteinaPct,
			CCS: decimal.NewFromInt32(l.CcsMil), CBT: decimal.NewFromInt32(l.CbtMil)}
	}
	return analises, nil
}

// Contestacao implements contestacao.Sessao.
func (s *Sessao) Contestacao(ctx context.Context, id uuid.UUID) (contestacao.Contestacao, error) {
	linha, err := s.q.Contestacao(ctx, id)
	if semLinhas(err) {
		return contestacao.Contestacao{}, contestacao.ErrNaoEncontrada
	}
	return contestada(linha), err
}

func contestada(l consultas.OperacionalContestacao) contestacao.Contestacao {
	c := contestacao.Contestacao{ID: l.ID, ProdutorID: int(l.ProdutorID), Mes: mes.Mes(l.Mes),
		VersaoContestada: int(l.VersaoContestada), Motivo: l.Motivo, Status: contestacao.Status(l.Status), Resposta: l.Resposta,
		AbertaEm: l.AbertaEm, ResponderAte: l.ResponderAte.Format(time.DateOnly), RespondidaEm: l.RespondidaEm}
	if l.Resultado != nil {
		resultado := contestacao.Resultado(*l.Resultado)
		c.Resultado = &resultado
	}
	if l.VersaoCalculoResultante != nil {
		versao := int(*l.VersaoCalculoResultante)
		c.VersaoResultante = &versao
	}
	return c
}

// Abrir implements contestacao.Sessao.
func (s *Sessao) Abrir(ctx context.Context, c contestacao.Contestacao) error {
	limite, err := time.Parse(time.DateOnly, c.ResponderAte)
	if err != nil {
		return err
	}
	return s.q.InserirContestacao(ctx, consultas.InserirContestacaoParams{ID: c.ID, ProdutorID: int32(c.ProdutorID),
		Mes: string(c.Mes), VersaoContestada: int32(c.VersaoContestada), Motivo: c.Motivo, AbertaEm: c.AbertaEm, ResponderAte: limite})
}

// Assumir implements contestacao.Sessao.
func (s *Sessao) Assumir(ctx context.Context, id uuid.UUID) (bool, error) {
	linhas, err := s.q.AssumirContestacao(ctx, id)
	return linhas == 1, err
}

// Responder implements contestacao.Sessao.
func (s *Sessao) Responder(ctx context.Context, c contestacao.Contestacao) (bool, error) {
	resultado := string(*c.Resultado)
	dados := consultas.ResponderContestacaoParams{ID: c.ID, Resultado: &resultado, Resposta: c.Resposta, RespondidaEm: c.RespondidaEm}
	if c.VersaoResultante != nil {
		versao := int32(*c.VersaoResultante)
		dados.VersaoCalculoResultante = &versao
	}
	linhas, err := s.q.ResponderContestacao(ctx, dados)
	return linhas == 1, err
}

// MudarStatus implements contestacao.Sessao.
func (s *Sessao) MudarStatus(ctx context.Context, p fechamento.Pagamento, para fechamento.Status) error {
	linhas, err := s.q.MudarStatus(ctx, consultas.MudarStatusParams{Para: string(para), De: string(p.Status),
		ProdutorID: int32(p.ProdutorID), Mes: string(p.Mes), VersaoCalculo: int32(p.Versao)})
	if err == nil && linhas != 1 {
		return fmt.Errorf("pagamento %d/%s v%d não está mais em %s", p.ProdutorID, p.Mes, p.Versao, p.Status)
	}
	return err
}
