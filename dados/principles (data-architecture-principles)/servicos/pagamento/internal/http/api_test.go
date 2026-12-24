package http_test

import (
	"context"
	"encoding/json"
	nethttp "net/http"
	"net/http/httptest"
	"os"
	"strings"
	"sync"
	"testing"
	"time"

	"ordenha/comum/bancoteste"
	"ordenha/comum/relogio"
	"ordenha/pagamento/internal/acesso"
	"ordenha/pagamento/internal/armazenamento"
	"ordenha/pagamento/internal/contestacao"
	"ordenha/pagamento/internal/dadospessoais"
	"ordenha/pagamento/internal/fechamento"
	"ordenha/pagamento/internal/http"
	"ordenha/pagamento/internal/mes"
)

const (
	senha = "senha-de-exemplo"
	chave = "AAECAwQFBgcICQoLDA0ODxAREhMUFRYXGBkaGxwdHh8="
	conta = `{"cpf": "529.982.247-25", "conta": {"banco": "001", "agencia": "1234", "numero": "98765-0"}}`
)

var banco *bancoteste.Banco

func TestMain(m *testing.M) { os.Exit(bancoteste.Executar(m, &banco, "sqlc/analitico.sql")) }

type cenario struct {
	*testing.T
	api     nethttp.Handler
	armazem armazenamento.Armazem
	agora   time.Time
}

// novo starts from March as section 19 describes it, after dbt and Soda ran.
func novo(t *testing.T) *cenario {
	banco.SQL(t, `truncate operacional.coleta, operacional.acesso, operacional.acesso_dado_pessoal, operacional.pagamento,
		operacional.fechamento, operacional.envio_erp, qualidade.execucao, qualidade.transformacao, analitico.fct_volume_mensal,
		analitico.fct_qualidade_mensal, analitico.int_amostras_validadas cascade`)
	banco.SQL(t, `update operacional.produtor set cpf_hash = null, conta_bancaria_cifrada = null`)
	banco.SQL(t, `grant select on all tables in schema analitico to pagamento, qualidade`)
	banco.SQL(t, `insert into operacional.coleta (id, tanque_id, instante, volume_litros, temperatura_c)
		select ('00000000-0000-0000-0000-0000000000' || dia)::uuid, 1, ('2027-03-' || dia || 'T06:40:00-03:00')::timestamptz, 420, 4
		from unnest(array['05', '19', '22']) dia`)
	banco.SQL(t, `insert into operacional.amostra (codigo_barras, coleta_id, colhida_em)
		select 'A-03' || right(id::text, 2), id, instante from operacional.coleta`)
	banco.SQL(t, `insert into operacional.analise values
		('A-0305', '2027-03-09', 3.72, 3.25, 310, 45, 'x'), ('A-0319', '2027-03-23', 3.68, 3.21, 290, 380, 'x'),
		('A-0322', '2027-03-25', 3.70, 3.22, 300, 60, 'x')`)
	banco.SQL(t, `insert into analitico.int_amostras_validadas
		select a.codigo_barras, 1042, case when a.codigo_barras = 'A-0322' then 'A-0319' end, colhida_em, 4, analisada_em, gordura_pct,
			proteina_pct, ccs_mil, cbt_mil, case when a.codigo_barras = 'A-0319' then 'SUBSTITUIDA' else 'VALIDA' end,
			case when a.codigo_barras = 'A-0319' then 'temperatura do tanque 9,0 °C' end, '2027-03', a.codigo_barras <> 'A-0319'
		from operacional.amostra a join operacional.analise using (codigo_barras)`)
	banco.SQL(t, `insert into analitico.fct_volume_mensal values (1042, '2027-03', 13020)`)
	banco.SQL(t, `insert into analitico.fct_qualidade_mensal values (1042, '2027-03', 3.7100, 3.2350, 304.96, 51.96)`)

	c := &cenario{T: t, armazem: armazenamento.Novo(banco.Pool(t, "pagamento")),
		agora: time.Date(2027, 4, 12, 8, 15, 0, 0, relogio.Fuso)}
	c.montar()
	c.transformar(true)
	c.verificar("APROVADA", "MES")
	return c
}

func (c *cenario) montar() {
	portaria, err := acesso.NovaPortaria(c.armazem)
	c.exigir(err)
	for _, u := range []acesso.Usuario{{Login: "financeiro", Papel: acesso.Financeiro}, {Login: "curador", Papel: acesso.Curador},
		{Login: "produtor-1042", Papel: acesso.Produtor, ProdutorID: 1042}, {Login: "produtor-1043", Papel: acesso.Produtor, ProdutorID: 1043}} {
		_, err := portaria.Criar(context.Background(), u, senha)
		c.exigir(err)
	}
	cofre, err := dadospessoais.NovoCofre(chave)
	c.exigir(err)
	agora := func() time.Time { return c.agora }
	c.api = http.API{Leituras: c.armazem, Portaria: portaria, Cofre: cofre, CatalogoURL: "http://catalogo",
		Fechamento: fechamento.Servico{Agora: agora, Armazem: func(ctx context.Context, f func(fechamento.Sessao) error) error {
			return c.armazem.EmTransacao(ctx, func(s *armazenamento.Sessao) error { return f(s) })
		}},
		Contestacao: contestacao.Servico{Agora: agora, Armazem: func(ctx context.Context, f func(contestacao.Sessao) error) error {
			return c.armazem.EmTransacao(ctx, func(s *armazenamento.Sessao) error { return f(s) })
		}}}.Rotas()
}

func (c *cenario) exigir(err error) {
	c.Helper()
	if err != nil {
		c.Fatal(err)
	}
}

func (c *cenario) transformar(sucesso bool) {
	banco.SQL(c.T, `insert into qualidade.transformacao values (gen_random_uuid(), clock_timestamp(), clock_timestamp(), $1)`, sucesso)
}

func (c *cenario) verificar(situacao, escopo string) {
	banco.SQL(c.T, `with e as (insert into qualidade.execucao (mes, iniciada_em) values ('2027-03', clock_timestamp()) returning id)
		insert into qualidade.resultado select id, 'Regra crítica', 'Completude', 't', 'Gerente', true, $2, $1 from e`, situacao, escopo)
}

// chamar expects a status and returns the body.
func (c *cenario) chamar(login, metodo, caminho, corpo string, status int) map[string]any {
	c.Helper()
	resposta := c.pedir(login, metodo, caminho, corpo)
	if resposta.Code != status {
		c.Fatalf("%s %s: esperava %d, veio %d %s", metodo, caminho, status, resposta.Code, resposta.Body)
	}
	var dados map[string]any
	_ = json.Unmarshal(resposta.Body.Bytes(), &dados)
	return dados
}

func (c *cenario) pedir(login, metodo, caminho, corpo string) *httptest.ResponseRecorder {
	pedido := httptest.NewRequest(metodo, caminho, strings.NewReader(corpo))
	pedido.SetBasicAuth(login, senha)
	resposta := httptest.NewRecorder()
	c.api.ServeHTTP(resposta, pedido)
	return resposta
}

func (c *cenario) conferir(dados map[string]any, esperado map[string]any) {
	c.Helper()
	for campo, valor := range esperado {
		if dados[campo] != valor {
			c.Errorf("%s: esperava %v, veio %v", campo, valor, dados[campo])
		}
	}
}

func codigos(extrato map[string]any) string {
	var lista []string
	for _, a := range extrato["analisesUsadas"].([]any) {
		lista = append(lista, a.(map[string]any)["codigo"].(string))
	}
	return strings.Join(lista, " ")
}

const extratoDeMarco = "/produtores/1042/pagamentos/2027-03"

func TestT11FechamentoDeMarco(t *testing.T) {
	c := novo(t)
	c.conferir(c.chamar("financeiro", "POST", "/fechamentos/2027-03", "", 200), map[string]any{"calculados": 1.0, "totalCalculado": "32810.4"})
	extrato := c.chamar("produtor-1042", "GET", extratoDeMarco, "", 200)
	c.conferir(extrato, map[string]any{"precoLitro": "2.52", "valorBruto": "32810.40", "status": "CALCULADO", "versao": 1.0, "tabelaPreco": "2027-01"})
	if codigos(extrato) != "A-0305 A-0322" || len(extrato["componentes"].([]any)) != 5 {
		t.Errorf("memória de cálculo: %v", extrato)
	}
	// Closing again without changes creates nothing.
	c.conferir(c.chamar("financeiro", "POST", "/fechamentos/2027-03", "", 200), map[string]any{"calculados": 0.0, "inalterados": 1.0})
}

func TestT12T13ContestacaoDoSeuGeraldo(t *testing.T) {
	c := novo(t)
	linhas, err := fechamento.LerPlanilha(strings.NewReader("produtor_id,litros,analises,preco_litro,valor_bruto\n1042,13020,A-0305;A-0319,2.49,32419.80\n"))
	c.exigir(err)
	c.exigir(c.armazem.EmTransacao(context.Background(), func(s *armazenamento.Sessao) error {
		return fechamento.ImportarPlanilha(context.Background(), s, "2027-03", linhas, c.agora)
	}))
	c.conferir(c.chamar("financeiro", "POST", "/fechamentos/2027-03", "", 200), map[string]any{"mantidos": 1.0, "calculados": 0.0})

	aberta := c.chamar("produtor-1042", "POST", extratoDeMarco+"/contestacoes", `{"motivo": "Minha CBT sempre fica abaixo de 100"}`, 201)
	c.conferir(aberta, map[string]any{"status": "ABERTA", "versaoContestada": 1.0, "responderAte": "2027-04-15"})
	c.chamar("produtor-1042", "POST", extratoDeMarco+"/contestacoes", `{"motivo": "de novo"}`, 409)
	caminho := "/contestacoes/" + aberta["id"].(string)
	resposta := `{"resultado": "PROCEDENTE", "resposta": "A amostra A-0319 era inválida."}`
	c.chamar("financeiro", "POST", caminho+"/resposta", resposta, 409) // nobody took the case yet
	c.chamar("financeiro", "POST", caminho+"/analise", "", 204)

	caso := c.chamar("financeiro", "GET", caminho, "", 200)
	if codigos(caso["extrato"].(map[string]any)) != "A-0305 A-0319" || len(caso["amostrasDoMes"].([]any)) != 3 {
		t.Errorf("caso: %v", caso)
	}
	c.conferir(c.chamar("financeiro", "POST", caminho+"/resposta", resposta, 200), map[string]any{"status": "RESPONDIDA", "versaoResultante": 2.0})
	c.chamar("financeiro", "POST", caminho+"/resposta", resposta, 409)

	extrato := c.chamar("produtor-1042", "GET", extratoDeMarco, "", 200)
	c.conferir(extrato, map[string]any{"versao": 2.0, "status": "RECALCULADO", "valorBruto": "32810.40", "valorAPagar": "390.60"})
	anterior := extrato["versoesAnteriores"].([]any)[0].(map[string]any)
	c.conferir(anterior, map[string]any{"versao": 1.0, "origem": "PLANILHA", "precoLitro": "2.49", "valorBruto": "32419.80"})

	// The difference goes with the payments of April, not with those of March.
	c.chamar("financeiro", "PUT", "/produtores/1042/dados-pessoais", conta, 204)
	c.chamar("financeiro", "POST", "/fechamentos/2027-03/envio", "", 409)
	envio := c.chamar("financeiro", "POST", "/fechamentos/2027-04/envio", "", 201)
	c.conferir(envio, map[string]any{"pagamentos": 1.0, "total": "390.6"})
}

func TestContestacaoImprocedente(t *testing.T) {
	c := novo(t)
	c.enviarMarco()
	caminho := "/contestacoes/" + c.chamar("produtor-1042", "POST", extratoDeMarco+"/contestacoes", `{"motivo": "Achei pouco"}`, 201)["id"].(string)
	c.chamar("financeiro", "POST", caminho+"/analise", "", 204)
	// Accepting a contestation that changes nothing would hide a wrong decision.
	c.chamar("financeiro", "POST", caminho+"/resposta", `{"resultado": "PROCEDENTE", "resposta": "ok"}`, 409)
	c.chamar("financeiro", "POST", caminho+"/resposta", `{"resultado": "IMPROCEDENTE", "resposta": "O cálculo está certo."}`, 200)
	c.conferir(c.chamar("financeiro", "GET", extratoDeMarco, "", 200), map[string]any{"versao": 1.0, "status": "ENVIADO"})
}

func (c *cenario) enviarMarco() {
	c.Helper()
	c.chamar("financeiro", "PUT", "/produtores/1042/dados-pessoais", conta, 204)
	c.chamar("financeiro", "POST", "/fechamentos/2027-03", "", 200)
	c.chamar("financeiro", "POST", "/fechamentos/2027-03/aprovacao", "", 200)
	c.chamar("financeiro", "POST", "/fechamentos/2027-03/envio", "", 201)
}

func TestPrazoDaContestacao(t *testing.T) {
	c := novo(t)
	c.enviarMarco()
	c.agora = time.Date(2027, 4, 21, 0, 0, 0, 0, relogio.Fuso)
	c.chamar("produtor-1042", "POST", extratoDeMarco+"/contestacoes", `{"motivo": "Atrasado"}`, 409)
	c.agora = time.Date(2027, 4, 20, 23, 59, 0, 0, relogio.Fuso)
	c.chamar("produtor-1042", "POST", extratoDeMarco+"/contestacoes", `{"motivo": " "}`, 422)
	c.chamar("produtor-1042", "POST", extratoDeMarco+"/contestacoes", `{"motivo": "No último minuto"}`, 201)
}

func TestSoFechaComDadosVerificados(t *testing.T) {
	c := novo(t)
	c.transformar(true) // the models changed after the rules ran
	c.chamar("financeiro", "POST", "/fechamentos/2027-03", "", 409)
	c.transformar(false)
	c.verificar("APROVADA", "MES")
	c.chamar("financeiro", "POST", "/fechamentos/2027-03", "", 409)
	c.chamar("financeiro", "POST", "/fechamentos/2027-04", "", 409) // not over yet
	c.chamar("financeiro", "POST", "/fechamentos/2027-02", "", 409) // never checked
	c.chamar("financeiro", "POST", "/fechamentos/marco", "", 422)
}

func TestT14ProdutorSemQualidade(t *testing.T) {
	c := novo(t)
	banco.SQL(t, `insert into analitico.fct_volume_mensal values (1043, '2027-03', 5000)`)
	c.verificar("REPROVADA", "PRODUTOR")
	banco.SQL(t, `insert into qualidade.produtor_reprovado select max(id), 'Regra crítica', 1043 from qualidade.execucao`)
	c.conferir(c.chamar("financeiro", "POST", "/fechamentos/2027-03", "", 200), map[string]any{"calculados": 1.0, "bloqueados": 1.0})
	c.conferir(c.chamar("produtor-1043", "GET", "/produtores/1043/pagamentos/2027-03", "", 200),
		map[string]any{"status": "BLOQUEADO", "valorBruto": nil, "motivoBloqueio": "Regra crítica"})
	c.conferir(c.chamar("financeiro", "POST", "/fechamentos/2027-03/aprovacao", "", 200), map[string]any{"aprovados": 1.0})
}

func TestRegraCriticaDoMesBloqueiaTodosAteSerResolvida(t *testing.T) {
	for _, situacao := range []string{"REPROVADA", "ERRO"} {
		c := novo(t)
		c.verificar(situacao, "MES")
		c.conferir(c.chamar("financeiro", "POST", "/fechamentos/2027-03", "", 200), map[string]any{"calculados": 0.0, "bloqueados": 1.0})
		c.conferir(c.chamar("financeiro", "POST", "/fechamentos/2027-03/aprovacao", "", 200), map[string]any{"aprovados": 0.0})
		c.verificar("APROVADA", "MES")
		c.chamar("financeiro", "POST", "/fechamentos/2027-03", "", 200)
		c.conferir(c.chamar("financeiro", "GET", extratoDeMarco, "", 200), map[string]any{"versao": 2.0, "status": "CALCULADO"})
	}
}

// An open payment recalculated has two versions. Approving both would pay twice.
func TestSoAUltimaVersaoEPaga(t *testing.T) {
	c := novo(t)
	c.chamar("financeiro", "PUT", "/produtores/1042/dados-pessoais", conta, 204)
	c.chamar("financeiro", "POST", "/fechamentos/2027-03", "", 200)
	banco.SQL(t, `update analitico.fct_volume_mensal set litros = 13440`)
	c.chamar("financeiro", "POST", "/fechamentos/2027-03", "", 200)
	c.conferir(c.chamar("financeiro", "POST", "/fechamentos/2027-03/aprovacao", "", 200), map[string]any{"aprovados": 1.0})
	c.conferir(c.chamar("financeiro", "POST", "/fechamentos/2027-03/envio", "", 201), map[string]any{"pagamentos": 1.0, "total": "33868.8"})
}

func TestFechamentosSimultaneos(t *testing.T) {
	c := novo(t)
	var grupo sync.WaitGroup
	for range 5 {
		grupo.Add(1)
		go func() {
			defer grupo.Done()
			if r := c.pedir("financeiro", "POST", "/fechamentos/2027-03", ""); r.Code != 200 {
				t.Errorf("veio %d %s", r.Code, r.Body)
			}
		}()
	}
	grupo.Wait()
	if total := bancoteste.Valor[int](t, banco, "select count(*)::int from operacional.pagamento"); total != 1 {
		t.Errorf("esperava 1 versão, há %d", total)
	}
}

func TestEnvioPedeConta(t *testing.T) {
	c := novo(t)
	c.chamar("financeiro", "POST", "/fechamentos/2027-03", "", 200)
	c.chamar("financeiro", "POST", "/fechamentos/2027-03/aprovacao", "", 200)
	if r := c.pedir("financeiro", "POST", "/fechamentos/2027-03/envio", ""); r.Code != 409 || !strings.Contains(r.Body.String(), "1042") {
		t.Fatalf("veio %d %s", r.Code, r.Body)
	}
	c.chamar("financeiro", "PUT", "/produtores/1042/dados-pessoais", conta, 204)
	envio := c.chamar("financeiro", "POST", "/fechamentos/2027-03/envio", "", 201)
	id, _ := json.Marshal(envio["id"])
	arquivo := c.pedir("financeiro", "GET", "/envios/"+string(id)+"/arquivo", "").Body.String()
	if !strings.Contains(arquivo, "PAGAMENTO,1042,2027-03,1,001,1234,98765-0,32810.40") {
		t.Errorf("arquivo: %s", arquivo)
	}
	c.chamar("financeiro", "POST", "/fechamentos/2027-03/envio", "", 409)
}

func TestAcessos(t *testing.T) {
	c := novo(t)
	c.enviarMarco()
	c.chamar("ninguem", "GET", extratoDeMarco, "", 401)
	c.chamar("produtor-1043", "GET", extratoDeMarco, "", 403)
	c.chamar("produtor-1043", "POST", extratoDeMarco+"/contestacoes", `{"motivo": "x"}`, 403)
	c.chamar("curador", "GET", extratoDeMarco, "", 403)
	c.chamar("curador", "POST", "/fechamentos/2027-03", "", 403)
	c.chamar("produtor-1042", "GET", "/contestacoes", "", 403)
	c.chamar("curador", "GET", "/qualidade/2027-03", "", 200)
	c.chamar("financeiro", "GET", "/contestacoes/nao-e-uuid", "", 404)
}

func TestLeituraDaContaRegistrada(t *testing.T) {
	c := novo(t)
	c.chamar("financeiro", "PUT", "/produtores/1042/dados-pessoais", conta, 204)
	c.chamar("curador", "GET", "/produtores/1042/conta-bancaria", "", 403)
	c.conferir(c.chamar("financeiro", "GET", "/produtores/1042/conta-bancaria", "", 200), map[string]any{"numero": "98765-0"})
	registros := bancoteste.Valor[string](t, banco,
		"select string_agg(usuario || ' ' || permitido, ', ' order by id) from operacional.acesso_dado_pessoal where produtor_id = 1042")
	if registros != "curador false, financeiro true" {
		t.Errorf("registros: %s", registros)
	}
}

// T16, in the database itself: not even pagamento reads the column without leaving a record.
func TestT16ContaBancariaNoBanco(t *testing.T) {
	for _, papel := range []string{"coleta", "laboratorio", "transformacao", "qualidade", "pagamento", "catalogo"} {
		pool := banco.Pool(t, papel)
		comandos := []string{"select conta_bancaria_cifrada from operacional.produtor"}
		if papel == "pagamento" {
			comandos = append(comandos, "delete from operacional.pagamento", "update operacional.pagamento set valor_bruto = 0",
				"delete from operacional.acesso_dado_pessoal")
		} else {
			comandos = append(comandos, "select operacional.ler_conta_bancaria(1042, 'x', 'x')", "select * from operacional.pagamento")
		}
		for _, sql := range comandos {
			if _, err := pool.Exec(context.Background(), sql); err == nil || !strings.Contains(err.Error(), "42501") {
				t.Errorf("%s: %s: esperava permissão negada, veio %v", papel, sql, err)
			}
		}
	}
}

func TestPlanilhaQueNaoFecha(t *testing.T) {
	c := novo(t)
	for nome, linha := range map[string]string{
		"valor diferente":        "1042,13020,A-0305;A-0319,2.49,32419.81",
		"análise de outro":       "1043,13020,A-0305;A-0319,2.49,32419.80",
		"análise que não existe": "1042,13020,A-0305;A-9999,2.49,32419.80",
	} {
		linhas, err := fechamento.LerPlanilha(strings.NewReader("produtor_id,litros,analises,preco_litro,valor_bruto\n" + linha + "\n"))
		c.exigir(err)
		err = c.armazem.EmTransacao(context.Background(), func(s *armazenamento.Sessao) error {
			return fechamento.ImportarPlanilha(context.Background(), s, mes.Mes("2027-03"), linhas, c.agora)
		})
		if err == nil {
			t.Errorf("%s: importou", nome)
		}
	}
}

// 2,400 producers, the size of the cooperative.
func TestMesInteiroDaCooperativa(t *testing.T) {
	c := novo(t)
	banco.SQL(t, `insert into operacional.produtor (id, nome) select n, 'Produtor ' || n from generate_series(10001, 12399) n on conflict do nothing`)
	banco.SQL(t, `insert into analitico.fct_volume_mensal select n, '2027-03', 7500 from generate_series(10001, 12399) n`)
	banco.SQL(t, `insert into analitico.fct_qualidade_mensal select n, '2027-03', 3.6, 3.2, 250, 80 from generate_series(10001, 12399) n`)
	inicio := time.Now()
	c.conferir(c.chamar("financeiro", "POST", "/fechamentos/2027-03", "", 200), map[string]any{"calculados": 2400.0})
	t.Logf("2.400 pagamentos em %s", time.Since(inicio))
}
