// Command pagamento closes the month, shows the statement and answers contestations.
//
//	pagamento                                        serves the API
//	pagamento fechar <AAAA-MM>                       closes a month
//	pagamento importar-planilha <AAAA-MM> <file>     records payments already made by the old spreadsheet
//	pagamento criar-acesso <login> <papel> [produtor]  creates a user, with the password from the standard input
//	pagamento saude                                  health check of the container
package main

import (
	"bufio"
	"context"
	"encoding/json"
	"errors"
	"fmt"
	"log/slog"
	"os"
	"strconv"
	"strings"

	"ordenha/comum/banco"
	"ordenha/comum/relogio"
	"ordenha/comum/servidor"
	"ordenha/pagamento/internal/acesso"
	"ordenha/pagamento/internal/armazenamento"
	"ordenha/pagamento/internal/contestacao"
	"ordenha/pagamento/internal/dadospessoais"
	"ordenha/pagamento/internal/fechamento"
	"ordenha/pagamento/internal/http"
	"ordenha/pagamento/internal/linhagem"
	"ordenha/pagamento/internal/mes"
)

const usuarioDaLinhaDeComando = "linha-de-comando"

var errUso = errors.New("uso: pagamento [fechar <AAAA-MM> | importar-planilha <AAAA-MM> <arquivo> | criar-acesso <login> <papel> [produtor] | saude]")

type aplicacao struct {
	armazem    armazenamento.Armazem
	agora      relogio.Relogio
	portaria   *acesso.Portaria
	fechamento fechamento.Servico
}

func main() {
	if err := executar(os.Args[1:]); err != nil {
		slog.Error("encerrado", "erro", err)
		os.Exit(1)
	}
}

func executar(argumentos []string) error {
	if len(argumentos) == 1 && argumentos[0] == "saude" {
		return servidor.Verificar()
	}
	ctx, parar := servidor.Contexto()
	defer parar()
	pool, err := banco.Conectar(ctx)
	if err != nil {
		return err
	}
	defer pool.Close()
	app, err := montar(armazenamento.Novo(pool))
	if err != nil {
		return err
	}
	switch {
	case len(argumentos) == 0:
		return app.servir(ctx)
	case len(argumentos) == 2 && argumentos[0] == "fechar":
		return app.fechar(ctx, argumentos[1])
	case len(argumentos) == 3 && argumentos[0] == "importar-planilha":
		return app.importarPlanilha(ctx, argumentos[1], argumentos[2])
	case (len(argumentos) == 3 || len(argumentos) == 4) && argumentos[0] == "criar-acesso":
		return app.criarAcesso(ctx, argumentos[1:])
	}
	return errUso
}

func montar(armazem armazenamento.Armazem) (aplicacao, error) {
	agora, err := relogio.DoAmbiente()
	if err != nil {
		return aplicacao{}, err
	}
	portaria, err := acesso.NovaPortaria(armazem)
	return aplicacao{armazem: armazem, agora: agora, portaria: portaria, fechamento: fechamento.Servico{Agora: agora,
		Armazem: func(ctx context.Context, operacao func(fechamento.Sessao) error) error {
			return armazem.EmTransacao(ctx, func(s *armazenamento.Sessao) error { return operacao(s) })
		}}}, err
}

func (a aplicacao) servir(ctx context.Context) error {
	cofre, err := dadospessoais.NovoCofre(os.Getenv("CHAVE_CIFRA_CONTA"))
	if err != nil {
		return err
	}
	if err := a.criarAcessosDeExemplo(ctx, os.Getenv("SENHA_INICIAL")); err != nil {
		return err
	}
	go linhagem.DoAmbiente().Acompanhar(ctx, a.armazem, a.agora)
	api := http.API{Fechamento: a.fechamento, Leituras: a.armazem, Portaria: a.portaria, Cofre: cofre,
		CatalogoURL: os.Getenv("CATALOGO_URL"),
		Contestacao: contestacao.Servico{Agora: a.agora,
			Armazem: func(ctx context.Context, operacao func(contestacao.Sessao) error) error {
				return a.armazem.EmTransacao(ctx, func(s *armazenamento.Sessao) error { return operacao(s) })
			}}}
	return servidor.Servir(ctx, api.Rotas())
}

// criarAcessosDeExemplo keeps the users that already exist, with their current passwords.
func (a aplicacao) criarAcessosDeExemplo(ctx context.Context, senha string) error {
	if senha == "" {
		return nil
	}
	for _, usuario := range []acesso.Usuario{
		{Login: "financeiro", Papel: acesso.Financeiro},
		{Login: "curador", Papel: acesso.Curador},
		{Login: "produtor-1042", Papel: acesso.Produtor, ProdutorID: 1042},
	} {
		if _, err := a.portaria.Criar(ctx, usuario, senha); err != nil {
			return fmt.Errorf("SENHA_INICIAL: %w", err)
		}
	}
	return nil
}

func (a aplicacao) fechar(ctx context.Context, texto string) error {
	m, err := mes.Ler(texto)
	if err != nil {
		return err
	}
	resumo, err := a.fechamento.Fechar(ctx, m, usuarioDaLinhaDeComando)
	if err != nil {
		return err
	}
	return json.NewEncoder(os.Stdout).Encode(resumo)
}

func (a aplicacao) importarPlanilha(ctx context.Context, texto, caminho string) error {
	m, err := mes.Ler(texto)
	if err != nil {
		return err
	}
	arquivo, err := os.Open(caminho)
	if err != nil {
		return err
	}
	defer arquivo.Close()
	linhas, err := fechamento.LerPlanilha(arquivo)
	if err != nil {
		return err
	}
	err = a.armazem.EmTransacao(ctx, func(s *armazenamento.Sessao) error {
		return fechamento.ImportarPlanilha(ctx, s, m, linhas, a.agora())
	})
	if err != nil {
		return err
	}
	fmt.Printf("%d pagamentos de %s importados como versão 1\n", len(linhas), m)
	return nil
}

func (a aplicacao) criarAcesso(ctx context.Context, argumentos []string) error {
	usuario := acesso.Usuario{Login: argumentos[0], Papel: acesso.Papel(argumentos[1])}
	if len(argumentos) == 3 {
		produtor, err := strconv.Atoi(argumentos[2])
		if err != nil {
			return errUso
		}
		usuario.ProdutorID = produtor
	}
	senha, _ := bufio.NewReader(os.Stdin).ReadString('\n')
	criado, err := a.portaria.Criar(ctx, usuario, strings.TrimRight(senha, "\r\n"))
	if err == nil && !criado {
		return fmt.Errorf("o acesso %s já existe", usuario.Login)
	}
	return err
}
