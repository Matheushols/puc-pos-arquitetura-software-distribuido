package armazenamento

import (
	"context"
	"time"

	"github.com/google/uuid"
	"github.com/jackc/pgx/v5/pgtype"
	"github.com/shopspring/decimal"

	"ordenha/pagamento/internal/acesso"
	"ordenha/pagamento/internal/armazenamento/consultas"
	"ordenha/pagamento/internal/contestacao"
	"ordenha/pagamento/internal/fechamento"
	"ordenha/pagamento/internal/mes"
	"ordenha/pagamento/internal/preco"
)

// Amostra is a sample of the producer as the validation model sees it now.
type Amostra struct {
	Codigo         string
	ContraprovaDe  *string
	ColhidaEm      time.Time
	TemperaturaC   decimal.Decimal
	AnalisadaEm    *time.Time
	Gordura        *decimal.Decimal
	Proteina       *decimal.Decimal
	CCS            *decimal.Decimal
	CBT            *decimal.Decimal
	Situacao       string
	MotivoInvalida *string
}

// Extrato is a producer's month: every version of the payment, from the newest, and the samples.
type Extrato struct {
	Produtor string
	Versoes  []fechamento.Pagamento
	Amostras []Amostra
}

// Extrato returns the versions with their calculation record. It has no versions when nothing was calculated.
func (a Armazem) Extrato(ctx context.Context, produtorID int, m mes.Mes) (Extrato, error) {
	q := a.consultas()
	linhas, err := q.VersoesDoPagamento(ctx, consultas.VersoesDoPagamentoParams{ProdutorID: int32(produtorID), Mes: string(m)})
	if err != nil || len(linhas) == 0 {
		return Extrato{}, err
	}
	produtor, err := q.Produtor(ctx, int32(produtorID))
	if err != nil {
		return Extrato{}, err
	}
	extrato := Extrato{Produtor: produtor.Nome}
	for _, l := range linhas {
		versao, err := memoria(ctx, q, l)
		if err != nil {
			return Extrato{}, err
		}
		extrato.Versoes = append(extrato.Versoes, versao)
	}
	extrato.Amostras, err = amostras(ctx, q, produtorID, m)
	return extrato, err
}

func memoria(ctx context.Context, q *consultas.Queries, l consultas.OperacionalPagamento) (fechamento.Pagamento, error) {
	p := pagamento(l)
	componentes, err := q.Componentes(ctx, consultas.ComponentesParams{ProdutorID: l.ProdutorID, Mes: l.Mes, VersaoCalculo: l.VersaoCalculo})
	if err != nil {
		return p, err
	}
	for _, c := range componentes {
		p.Componentes = append(p.Componentes, preco.Componente{Nome: c.Componente, ValorMedido: c.ValorMedido, Faixa: c.Faixa, ValorPorLitro: c.ValorPorLitro})
	}
	p.Analises, err = q.AnalisesUsadas(ctx, consultas.AnalisesUsadasParams{ProdutorID: l.ProdutorID, Mes: l.Mes, VersaoCalculo: l.VersaoCalculo})
	return p, err
}

func amostras(ctx context.Context, q *consultas.Queries, produtorID int, m mes.Mes) ([]Amostra, error) {
	linhas, err := q.AmostrasDoMes(ctx, consultas.AmostrasDoMesParams{ProdutorID: int32(produtorID), MesReferencia: string(m)})
	lista := make([]Amostra, len(linhas))
	for i, l := range linhas {
		lista[i] = Amostra{Codigo: l.CodigoBarras, ContraprovaDe: l.ContraprovaDe, ColhidaEm: l.ColhidaEm.Time,
			TemperaturaC: l.TemperaturaC, AnalisadaEm: data(l.AnalisadaEm), Gordura: l.GorduraPct, Proteina: l.ProteinaPct,
			CCS: l.CcsMil, CBT: l.CbtMil, Situacao: l.Situacao, MotivoInvalida: l.MotivoInvalida}
	}
	return lista, err
}

func data(d pgtype.Date) *time.Time {
	if !d.Valid {
		return nil
	}
	return &d.Time
}

// Contestacao returns contestacao.ErrNaoEncontrada when it does not exist.
func (a Armazem) Contestacao(ctx context.Context, id uuid.UUID) (contestacao.Contestacao, error) {
	return (&Sessao{a.consultas()}).Contestacao(ctx, id)
}

// Contestacoes lists the oldest first. An empty status lists all.
func (a Armazem) Contestacoes(ctx context.Context, status string) ([]contestacao.Contestacao, error) {
	var filtro *string
	if status != "" {
		filtro = &status
	}
	linhas, err := a.consultas().Contestacoes(ctx, filtro)
	lista := make([]contestacao.Contestacao, len(linhas))
	for i, l := range linhas {
		lista[i] = contestada(l)
	}
	return lista, err
}

// Regra is the last result of a quality rule.
type Regra struct {
	Regra    string `json:"regra"`
	Dimensao string `json:"dimensao"`
	Tabela   string `json:"tabela"`
	Dono     string `json:"dono"`
	Critica  bool   `json:"critica"`
	Escopo   string `json:"escopo"`
	Situacao string `json:"situacao"`
}

// Qualidade returns the results of the last check of the month and when it ran. Without one, the list is empty.
func (a Armazem) Qualidade(ctx context.Context, m mes.Mes) ([]Regra, time.Time, error) {
	execucao, err := a.consultas().UltimaExecucao(ctx, string(m))
	if semLinhas(err) {
		return nil, time.Time{}, nil
	}
	if err != nil {
		return nil, time.Time{}, err
	}
	linhas, err := a.consultas().Resultados(ctx, execucao.ID)
	regras := make([]Regra, len(linhas))
	for i, l := range linhas {
		regras[i] = Regra(l)
	}
	return regras, execucao.IniciadaEm, err
}

// PagamentoDoEnvio is a line of the file for the ERP.
type PagamentoDoEnvio struct {
	ProdutorID int
	Mes        string
	Versao     int
	Diferenca  bool
	Valor      decimal.Decimal
}

// PagamentosDoEnvio lists what a shipment pays.
func (a Armazem) PagamentosDoEnvio(ctx context.Context, envioID int64) ([]PagamentoDoEnvio, error) {
	linhas, err := a.consultas().PagamentosDoEnvio(ctx, &envioID)
	lista := make([]PagamentoDoEnvio, len(linhas))
	for i, l := range linhas {
		lista[i] = PagamentoDoEnvio{int(l.ProdutorID), l.Mes, int(l.VersaoCalculo), !l.ValorBruto.Equal(*l.ValorAPagar), *l.ValorAPagar}
	}
	return lista, err
}

// GravarDadosPessoais reports false when the producer does not exist.
func (a Armazem) GravarDadosPessoais(ctx context.Context, produtorID int, cpfHash string, contaCifrada []byte) (bool, error) {
	linhas, err := a.consultas().GravarDadosPessoais(ctx, consultas.GravarDadosPessoaisParams{
		ID: int32(produtorID), CpfHash: &cpfHash, ContaBancariaCifrada: contaCifrada})
	return linhas == 1, err
}

// ContaCifrada reads the account and leaves a record of who read it and why. It is nil when there is none.
func (a Armazem) ContaCifrada(ctx context.Context, produtorID int, usuario, finalidade string) ([]byte, error) {
	return a.consultas().LerContaBancaria(ctx, consultas.LerContaBancariaParams{
		ProdutorID: int32(produtorID), Usuario: usuario, Finalidade: finalidade})
}

// RegistrarAcessoNegado records an attempt to read an account without permission.
func (a Armazem) RegistrarAcessoNegado(ctx context.Context, produtorID int, usuario, finalidade string) error {
	return a.consultas().RegistrarAcessoNegado(ctx, consultas.RegistrarAcessoNegadoParams{
		ProdutorID: int32(produtorID), Usuario: usuario, Finalidade: finalidade})
}

// Usuario implements acesso.Repositorio.
func (a Armazem) Usuario(ctx context.Context, login string) (acesso.Usuario, []byte, bool, error) {
	linha, err := a.consultas().Acesso(ctx, login)
	if semLinhas(err) {
		return acesso.Usuario{}, nil, false, nil
	}
	usuario := acesso.Usuario{Login: linha.Login, Papel: acesso.Papel(linha.Papel)}
	if linha.ProdutorID != nil {
		usuario.ProdutorID = int(*linha.ProdutorID)
	}
	return usuario, []byte(linha.SenhaHash), err == nil, err
}

// CriarAcesso implements acesso.Repositorio.
func (a Armazem) CriarAcesso(ctx context.Context, usuario acesso.Usuario, senhaHash []byte) (bool, error) {
	dados := consultas.InserirAcessoParams{Login: usuario.Login, SenhaHash: string(senhaHash), Papel: string(usuario.Papel)}
	if usuario.ProdutorID != 0 {
		produtor := int32(usuario.ProdutorID)
		dados.ProdutorID = &produtor
	}
	linhas, err := a.consultas().InserirAcesso(ctx, dados)
	return linhas == 1, err
}

// HaFechamentoSemLinhagem implements linhagem.Pendencias.
func (a Armazem) HaFechamentoSemLinhagem(ctx context.Context) (bool, error) {
	return a.consultas().FechamentosSemLinhagem(ctx)
}

// MarcarLinhagem implements linhagem.Pendencias.
func (a Armazem) MarcarLinhagem(ctx context.Context, quando time.Time) error {
	return a.consultas().MarcarLinhagem(ctx, &quando)
}
