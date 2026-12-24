package main

import (
	"context"
	"fmt"
	"os"
	"slices"
	"strconv"
	"strings"
	"text/tabwriter"
	"time"

	"cuidar/plataforma/internal/contrato"
	"cuidar/plataforma/internal/dominio"
	"cuidar/plataforma/internal/modelos"
	"cuidar/plataforma/internal/politicas"
	"cuidar/plataforma/internal/publicacao"
	"cuidar/plataforma/internal/registro"
)

const (
	formatoDia    = "02/01/2006"
	esperaLeitura = 20 * time.Second
)

func criar(_ context.Context, a argumentos) error {
	nomeDominio, produto, ok := strings.Cut(a.posicionais[0], "/")
	if !ok {
		return fmt.Errorf("use <dominio>/<produto>")
	}
	dominios, err := dominio.Carregar(pastaGovernanca())
	if err != nil {
		return err
	}
	d, err := dominios.PorNome(nomeDominio)
	if err != nil {
		return err
	}
	pasta, err := modelos.Criar(pastaDominios(), d, produto)
	if err != nil {
		return err
	}
	fmt.Printf("criado: %s\nedite contrato.yaml e transformacao.sql, e rode: malha validar %s\n", pasta, produto)
	return nil
}

func validar(ctx context.Context, a argumentos) error {
	s, err := servicoLocal()
	if err != nil {
		return err
	}
	p, err := abrirProduto(s, a)
	if err != nil {
		return err
	}
	fmt.Println(p.Contrato.ID, p.Contrato.Versao)
	if err := s.Validar(ctx, p.Contrato); err != nil {
		return err
	}
	fmt.Println("VÁLIDO: contrato e políticas")
	return nil
}

func compatibilidade(ctx context.Context, a argumentos) error {
	s, p, malha, err := prepararProduto(ctx, a)
	if err != nil {
		return err
	}
	c, err := s.Comparar(malha, p.Contrato)
	if err != nil {
		return err
	}
	if c.Primeira {
		fmt.Printf("%s %s: primeira publicação\n", p.Contrato.ID, p.Contrato.Versao)
		return nil
	}
	fmt.Printf("%s %s → %s\n\n", p.Contrato.ID, c.De, c.Para)
	incompativel := c.Exigido() == contrato.Maior
	fmt.Println(map[bool]string{true: "INCOMPATÍVEL", false: "COMPATÍVEL"}[incompativel])
	for _, m := range c.Mudancas {
		fmt.Println("  -", m.Descricao)
	}
	mostrarAfetados(c)
	if c.Suficiente() {
		if incompativel {
			fmt.Printf("\nA versão maior já anuncia a mudança. Mantenha a v%d por 60 dias (RN09).\n", c.De.Maior)
		}
		return nil
	}
	if minima := c.De.Minima(c.Exigido()); incompativel {
		return fmt.Errorf("\nPara publicar, use uma versão maior (%s) no caminho v%d/ e mantenha a v%d por 60 dias (RN09).", minima, minima.Maior, c.De.Maior)
	} else {
		return fmt.Errorf("\nPara publicar, use ao menos a versão %s.", minima)
	}
}

func mostrarAfetados(c publicacao.Compatibilidade) {
	if len(c.Afetados) == 0 {
		return
	}
	var campos []string
	for _, m := range c.Incompativeis() {
		usado := slices.ContainsFunc(c.Afetados, func(r registro.Consumo) bool { return slices.Contains(r.Campos, m.Campo) })
		if usado {
			campos = append(campos, m.Campo)
		}
	}
	detalhe := ""
	if len(campos) > 0 {
		detalhe = " (usam " + strings.Join(campos, ", ") + ")"
	}
	fmt.Printf("\nConsumidores afetados%s:\n", detalhe)
	for _, r := range c.Afetados {
		fmt.Printf("  - %s (v%d)\n", r.Uso, r.Maior)
	}
}

func prepararProduto(ctx context.Context, a argumentos) (*publicacao.Servico, *publicacao.Produto, *registro.Malha, error) {
	s, err := servico()
	if err != nil {
		return nil, nil, nil, err
	}
	p, err := abrirProduto(s, a)
	if err != nil {
		return nil, nil, nil, err
	}
	malha, err := s.Registro.Carregar(ctx)
	return s, p, malha, err
}

func construir(ctx context.Context, a argumentos) error {
	return construirE(ctx, a, func(c *publicacao.Construcao) error { return nil })
}

func medir(ctx context.Context, a argumentos) error {
	return construirE(ctx, a, func(c *publicacao.Construcao) error {
		mostrarVerificacoes(c.Verificacoes)
		return publicacao.Reprovacoes(c.Verificacoes)
	})
}

func construirE(ctx context.Context, a argumentos, depois func(*publicacao.Construcao) error) error {
	s, p, malha, err := prepararProduto(ctx, a)
	if err != nil {
		return err
	}
	c, err := s.Construir(ctx, malha, p)
	if err != nil {
		return err
	}
	defer c.Descartar()
	fmt.Printf("%s %s: %d linhas construídas, nada publicado\n", p.Contrato.ID, p.Contrato.Versao, c.Linhas)
	return depois(c)
}

func mostrarVerificacoes(resultados []registro.Resultado) {
	for _, r := range resultados {
		situacao := "ok       "
		if !r.Aprovada {
			situacao = "REPROVADA"
		}
		fmt.Printf("  %s %s: %v (esperado %s)\n", situacao, r.Verificacao, r.Valor, r.Esperado)
	}
}

func publicar(ctx context.Context, a argumentos) error {
	s, err := servico()
	if err != nil {
		return err
	}
	p, err := abrirProduto(s, a)
	if err != nil {
		return err
	}
	r, err := s.Publicar(ctx, p)
	if err != nil {
		return fmt.Errorf("%s %s: %w", p.Contrato.ID, p.Contrato.Versao, err)
	}
	mostrarVerificacoes(r.Verificacoes)
	fmt.Printf("PUBLICADO %s %s: %d linhas em %s\n", r.Produto, r.Versao, r.Linhas, r.Caminho)
	for _, c := range r.Avisados {
		fmt.Printf("  avisado da nova versão: %s (usa a v%d)\n", c.Uso, c.Maior)
	}
	return nil
}

func lerMaior(texto string) (int, error) {
	numero, err := strconv.Atoi(strings.TrimPrefix(texto, "v"))
	if err != nil || numero < 0 {
		return 0, fmt.Errorf("versão maior inválida '%s': use v1", texto)
	}
	return numero, nil
}

func retirar(ctx context.Context, a argumentos) error {
	maior, err := lerMaior(a.posicionais[1])
	if err != nil {
		return err
	}
	s, err := servico()
	if err != nil {
		return err
	}
	id := s.Dominio.Bucket + "." + a.posicionais[0]
	if err := s.Retirar(ctx, id, maior); err != nil {
		return err
	}
	fmt.Printf("RETIRADA: %s v%d\n", id, maior)
	return nil
}

func consumir(ctx context.Context, a argumentos) error {
	s, err := servico()
	if err != nil {
		return err
	}
	pedido := publicacao.PedidoConsumo{Produto: a.posicionais[0], Uso: a.opcoes["para"], Proposito: a.opcoes["proposito"]}
	if campos := a.opcoes["campos"]; campos != "" {
		for _, campo := range strings.Split(campos, ",") {
			pedido.Campos = append(pedido.Campos, strings.TrimSpace(campo))
		}
	}
	if versao := a.opcoes["versao"]; versao != "" {
		if pedido.Maior, err = lerMaior(versao); err != nil {
			return err
		}
	}
	consumos, err := s.Consumir(ctx, pedido, ".")
	if err != nil {
		return err
	}
	for _, c := range consumos {
		fmt.Printf("REGISTRADO: %s usa %s v%d (%s)\n", c.Uso, c.Produto, c.Maior, strings.Join(c.Campos, ", "))
	}
	if err := pedirPermissoes(ctx); err != nil {
		return err
	}
	return s.EsperarAcesso(ctx, consumos[0], esperaLeitura)
}

func avisos(ctx context.Context, _ argumentos) error {
	s, err := servico()
	if err != nil {
		return err
	}
	malha, err := s.Registro.Carregar(ctx)
	if err != nil {
		return err
	}
	lista := malha.Avisos(s.Dominio.Nome)
	if len(lista) == 0 {
		fmt.Println("nenhuma versão nova dos produtos que o domínio consome")
	}
	for _, a := range lista {
		fmt.Printf("%s %s, publicada em %s: %s\n  %s usa a v%d", a.Versao.Produto, a.Versao.Versao, a.Versao.AprovadaEm.Format(formatoDia),
			strings.Join(a.Versao.Mudancas, "; "), a.Consumo.Uso, a.Consumo.Maior)
		if !a.Prazo.IsZero() {
			fmt.Printf(", que pode ser retirada a partir de %s", a.Prazo.Format(formatoDia))
		}
		fmt.Println()
	}
	return nil
}

func consultar(ctx context.Context, a argumentos) error {
	s, err := servico()
	if err != nil {
		return err
	}
	produto := a.opcoes["produto"]
	if produto != "" {
		produto = s.Dominio.Bucket + "." + produto
	}
	colunas, linhas, err := s.Consultar(ctx, a.posicionais[0], produto)
	if err != nil {
		return err
	}
	tabela := tabwriter.NewWriter(os.Stdout, 0, 0, 2, ' ', 0)
	fmt.Fprintln(tabela, strings.Join(colunas, "\t"))
	for _, linha := range linhas {
		fmt.Fprintln(tabela, strings.Join(linha, "\t"))
	}
	return tabela.Flush()
}

func testarPoliticas(ctx context.Context, _ argumentos) error {
	testes, err := politicas.Em(pastaGovernanca()).Testar(ctx)
	for _, t := range testes {
		fmt.Printf("%s  %s\n", map[bool]string{true: "ok    ", false: "FALHOU"}[t.Passou], t.Nome)
	}
	if err == nil {
		fmt.Printf("%d testes aprovados\n", len(testes))
	}
	return err
}
