// Package ouro reads the gold layer, always in its last version.
package ouro

import (
	"context"
	"database/sql"
	"errors"
	"fmt"
	"strings"
	"sync"
	"time"

	"pedal/servicos/comum/lago"
	"pedal/servicos/comum/relogio"
)

var (
	// ErrNaoEncontrado is when the station or the month is not in the table.
	ErrNaoEncontrado = errors.New("não encontrado")
	// ErrNaoCalculada is before the first run of the transformations.
	ErrNaoCalculada = errors.New("a camada ouro ainda não foi calculada")
)

// Ouro is the open lakehouse, only for reading. It opens again after a failure.
type Ouro struct {
	configuracao lago.Configuracao
	mu           sync.Mutex
	db           *sql.DB
}

// Abrir attaches the lakehouse in read-only mode.
func Abrir(ctx context.Context, c lago.Configuracao) (*Ouro, error) {
	c.SomenteLeitura = true
	o := &Ouro{configuracao: c}
	_, err := o.conexao(ctx)
	return o, err
}

func (o *Ouro) conexao(ctx context.Context) (*sql.DB, error) {
	o.mu.Lock()
	defer o.mu.Unlock()
	if o.db != nil {
		return o.db, nil
	}
	db, err := lago.Abrir(ctx, o.configuracao)
	if err != nil {
		return nil, err
	}
	o.db = db
	return db, nil
}

func (o *Ouro) descartar(db *sql.DB) {
	o.mu.Lock()
	defer o.mu.Unlock()
	if o.db == db {
		o.db = nil
		_ = db.Close()
	}
}

// Fechar releases the memory.
func (o *Ouro) Fechar() error {
	o.mu.Lock()
	defer o.mu.Unlock()
	if o.db == nil {
		return nil
	}
	return o.db.Close()
}

// Instante is read in the time of Recife: DuckDB returns UTC.
type Instante struct{ time.Time }

// Scan is used by database/sql.
func (i *Instante) Scan(valor any) error {
	instante, ok := valor.(time.Time)
	if !ok {
		return fmt.Errorf("%T não é um instante", valor)
	}
	i.Time = instante.In(relogio.Recife)
	return nil
}

// ler runs the query and converts each row.
func ler[T any](ctx context.Context, o *Ouro, converter func(*sql.Rows) (T, error), consulta string, argumentos ...any) ([]T, error) {
	db, err := o.conexao(ctx)
	if err != nil {
		return nil, err
	}
	itens, err := lerDe(ctx, db, converter, consulta, argumentos...)
	switch {
	case err == nil:
		return itens, nil
	case strings.Contains(err.Error(), "does not exist"):
		return nil, ErrNaoCalculada
	case ctx.Err() == nil:
		o.descartar(db)
	}
	return nil, err
}

func lerDe[T any](ctx context.Context, db *sql.DB, converter func(*sql.Rows) (T, error), consulta string, argumentos ...any) ([]T, error) {
	linhas, err := db.QueryContext(ctx, consulta, argumentos...)
	if err != nil {
		return nil, err
	}
	defer func() { _ = linhas.Close() }()
	itens := []T{}
	for linhas.Next() {
		item, err := converter(linhas)
		if err != nil {
			return nil, err
		}
		itens = append(itens, item)
	}
	return itens, linhas.Err()
}

// Previsao of the balance of a station (RN09 and RN10).
type Previsao struct {
	EstacaoID           int       `json:"estacaoId"`
	Estacao             string    `json:"estacao"`
	Nome                string    `json:"nome"`
	Bairro              string    `json:"bairro"`
	CalculadaEm         Instante  `json:"calculadaEm"`
	EstadoEm            Instante  `json:"estadoEm"`
	BicicletasAgora     int       `json:"bicicletasAgora"`
	VagasAgora          int       `json:"vagasAgora"`
	RetiradasPorMinuto  float64   `json:"retiradasPorMinuto"`
	DevolucoesPorMinuto float64   `json:"devolucoesPorMinuto"`
	SaldoPorMinuto      float64   `json:"saldoPorMinuto"`
	BicicletasEm60Min   float64   `json:"bicicletasEm60Min"`
	MinutosAteVazia     *int      `json:"minutosAteVazia"`
	VaziaEm             *Instante `json:"vaziaEm"`
	Alerta              bool      `json:"alerta"`
}

// The table keeps the exact values. The people read minutes.
const consultaPrevisao = `SELECT estacao_id, slug, nome, bairro, calculada_em, estado_em, bicicletas_agora, vagas_agora,
	round(CAST(retiradas_por_minuto AS DOUBLE), 2), round(CAST(devolucoes_por_minuto AS DOUBLE), 2),
	round(CAST(saldo_por_minuto AS DOUBLE), 2), round(CAST(bicicletas_em_60_min AS DOUBLE), 1),
	CASE WHEN vazia_em IS NOT NULL THEN CAST(round(minutos_ate_vazia) AS INTEGER) END,
	date_trunc('minute', vazia_em + INTERVAL 30 SECOND), alerta
	FROM lago.ouro.previsao_saldo_estacao `

func lerPrevisao(l *sql.Rows) (p Previsao, err error) {
	err = l.Scan(&p.EstacaoID, &p.Estacao, &p.Nome, &p.Bairro, &p.CalculadaEm, &p.EstadoEm, &p.BicicletasAgora, &p.VagasAgora,
		&p.RetiradasPorMinuto, &p.DevolucoesPorMinuto, &p.SaldoPorMinuto, &p.BicicletasEm60Min, &p.MinutosAteVazia, &p.VaziaEm, &p.Alerta)
	return p, err
}

// Previsao returns the forecast of one station, by its name in the topic (marco-zero) or its number.
func (o *Ouro) Previsao(ctx context.Context, estacao string) (Previsao, error) {
	itens, err := ler(ctx, o, lerPrevisao, consultaPrevisao+"WHERE slug = ? OR CAST(estacao_id AS VARCHAR) = ?", estacao, estacao)
	if err != nil {
		return Previsao{}, err
	}
	if len(itens) == 0 {
		return Previsao{}, ErrNaoEncontrado
	}
	return itens[0], nil
}

// Previsoes returns all the stations, the most urgent first.
func (o *Ouro) Previsoes(ctx context.Context, soAlertas bool) ([]Previsao, error) {
	return ler(ctx, o, lerPrevisao, consultaPrevisao+"WHERE alerta OR NOT CAST(? AS BOOLEAN) ORDER BY vazia_em NULLS LAST, slug", soAlertas)
}

// Bicicleta that needs maintenance.
type Bicicleta struct {
	ID                  string    `json:"id"`
	Modelo              string    `json:"modelo"`
	Eletrica            bool      `json:"eletrica"`
	VersaoFirmware      int       `json:"versaoFirmware"`
	Motivos             []string  `json:"motivos"`
	BateriaPct          *float64  `json:"bateriaPct"`
	TemperaturaBateriaC *float64  `json:"temperaturaBateriaC"`
	Defeito             *string   `json:"defeito"`
	RelatadoEm          *Instante `json:"relatadoEm"`
}

// Manutencao returns the bicycles with a problem, the ones with more reasons first.
func (o *Ouro) Manutencao(ctx context.Context) ([]Bicicleta, error) {
	return ler(ctx, o, func(l *sql.Rows) (b Bicicleta, err error) {
		var motivos string
		err = l.Scan(&b.ID, &b.Modelo, &b.Eletrica, &b.VersaoFirmware, &motivos, &b.BateriaPct, &b.TemperaturaBateriaC, &b.Defeito, &b.RelatadoEm)
		b.Motivos = strings.Split(motivos, "|")
		return b, err
	}, `SELECT bicicleta_id, modelo, eletrica, versao_firmware, array_to_string(motivos, '|'), bateria_pct, temperatura_bateria_c, defeito, relatado_em
		FROM lago.ouro.manutencao_bicicletas ORDER BY len(motivos) DESC, 'bateria quente' IN motivos DESC, bicicleta_id`)
}

// Indicador of a neighborhood in a month, for the city hall.
type Indicador struct {
	Bairro       string  `json:"bairro"`
	FaixaHoraria string  `json:"faixaHoraria"`
	Viagens      int     `json:"viagens"`
	KmPedalados  float64 `json:"kmPedalados"`
	CO2EvitadoKg float64 `json:"co2EvitadoKg"`
}

// Indicadores returns the closed month (2027-04).
func (o *Ouro) Indicadores(ctx context.Context, mes string) ([]Indicador, error) {
	itens, err := ler(ctx, o, func(l *sql.Rows) (i Indicador, err error) {
		return i, l.Scan(&i.Bairro, &i.FaixaHoraria, &i.Viagens, &i.KmPedalados, &i.CO2EvitadoKg)
	}, `SELECT bairro, faixa_horaria, viagens, CAST(km_pedalados AS DOUBLE), CAST(co2_evitado_kg AS DOUBLE)
		FROM lago.ouro.indicadores_mensais_prefeitura WHERE mes = ? ORDER BY bairro, faixa_horaria`, mes)
	if err == nil && len(itens) == 0 {
		return nil, ErrNaoEncontrado
	}
	return itens, err
}

// Sinal of the health of the data.
type Sinal struct {
	Sinal     string   `json:"sinal"`
	Alvo      *string  `json:"alvo,omitempty"`
	Situacao  string   `json:"situacao"`
	Valor     *float64 `json:"valor"`
	Limite    float64  `json:"limite"`
	Descricao string   `json:"descricao"`
	MedidoEm  Instante `json:"medidoEm"`
}

func lerSinal(l *sql.Rows) (s Sinal, err error) {
	return s, l.Scan(&s.Sinal, &s.Alvo, &s.Situacao, &s.Valor, &s.Limite, &s.Descricao, &s.MedidoEm)
}

// Sinais returns what the transformations measured: volume, duplicates and invalid GPS.
func (o *Ouro) Sinais(ctx context.Context) ([]Sinal, error) {
	return ler(ctx, o, lerSinal, `SELECT sinal, alvo, situacao, CAST(valor AS DOUBLE), CAST(limite AS DOUBLE), descricao, medido_em
		FROM lago.plataforma.sinais ORDER BY sinal, valor DESC`)
}

// TestesFalhando returns the models and tests whose last run was not a success.
func (o *Ouro) TestesFalhando(ctx context.Context) ([]Sinal, error) {
	return ler(ctx, o, lerSinal, `SELECT 'testes', no, 'alerta', CAST(falhas AS DOUBLE), 0.0,
			'falhou na última execução: a camada ouro continua na última versão boa', inicio
		FROM (SELECT no, max(inicio) AS inicio, arg_max(status, inicio) AS status, arg_max(falhas, inicio) AS falhas
			FROM lago.plataforma.execucoes WHERE status <> 'skipped' GROUP BY no)
		WHERE status IN ('fail', 'error') ORDER BY no`)
}

// UltimoRecebimento comes from the statistics of the catalog: the API has no permission to read the files of the bronze layer.
func (o *Ouro) UltimoRecebimento(ctx context.Context) (*Instante, error) {
	itens, err := ler(ctx, o, func(l *sql.Rows) (t *Instante, err error) { return t, l.Scan(&t) },
		`SELECT max(CAST(e.max_value AS TIMESTAMPTZ))
		FROM __ducklake_metadata_lago.ducklake_table_column_stats AS e
		JOIN __ducklake_metadata_lago.ducklake_table AS t USING (table_id)
		JOIN __ducklake_metadata_lago.ducklake_column AS c USING (table_id, column_id)
		WHERE t.table_name = 'eventos_brutos' AND t.end_snapshot IS NULL AND c.column_name = 'recebido_em' AND c.end_snapshot IS NULL`)
	if err != nil {
		return nil, fmt.Errorf("último recebimento: %w", err)
	}
	return itens[0], nil
}
