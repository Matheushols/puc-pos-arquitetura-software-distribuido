// Command malha is the self-service platform of the mesh. See ajuda for the commands.
package main

import (
	"context"
	"errors"
	"fmt"
	"os"
	"os/signal"
	"syscall"

	"cuidar/plataforma/internal/analitico"
)

const ajuda = `uso: malha <comando>, na pasta de um domínio

  criar <dominio>/<produto>       cria a pasta do produto a partir do modelo
  validar <produto>               valida o contrato e as políticas          [--contrato arquivo]
  compatibilidade <produto>       compara com a versão publicada            [--contrato arquivo]
  construir <produto>             constrói sem publicar e mostra uma amostra [--contrato arquivo]
  qualidade <produto>             constrói e mede a qualidade               [--contrato arquivo]
  publicar <produto>              faz tudo isso e publica                   [--contrato arquivo]
  retirar <produto> <versão>      encerra uma versão maior, como v1
  consumir <dominio.produto>      registra o domínio como consumidor        [--campos a,b] [--versao v1] [--para uso] [--proposito texto]
  avisos                          versões novas dos produtos que o domínio consome
  consultar <sql>                 consulta com produto('dominio.produto')   [--produto nome]
  testar-politicas                roda os testes das políticas
  catalogo                        gera o catálogo em HTML                   [--saida arquivo] [--servir :8090]`

type comando func(ctx context.Context, a argumentos) error

var comandos = map[string]struct {
	executar    comando
	posicionais int
	opcoes      []string
}{
	"criar":            {criar, 1, nil},
	"validar":          {validar, 1, []string{"contrato"}},
	"compatibilidade":  {compatibilidade, 1, []string{"contrato"}},
	"construir":        {construir, 1, []string{"contrato"}},
	"qualidade":        {medir, 1, []string{"contrato"}},
	"publicar":         {publicar, 1, []string{"contrato"}},
	"retirar":          {retirar, 2, nil},
	"consumir":         {consumir, 1, []string{"campos", "versao", "para", "proposito"}},
	"avisos":           {avisos, 0, nil},
	"consultar":        {consultar, 1, []string{"produto"}},
	"testar-politicas": {testarPoliticas, 0, nil},
	"catalogo":         {gerarCatalogo, 0, []string{"saida", "servir"}},
	// Used by the containers, not by people.
	"identidades": {identidadesIniciais, 0, nil},
	"extensoes":   {func(ctx context.Context, _ argumentos) error { return analitico.InstalarExtensoes(ctx) }, 0, nil},
	"saude":       {saude, 0, nil},
}

func main() {
	ctx, parar := signal.NotifyContext(context.Background(), os.Interrupt, syscall.SIGTERM)
	defer parar()
	if err := executar(ctx, os.Args[1:]); err != nil {
		fmt.Fprintln(os.Stderr, err)
		os.Exit(1)
	}
}

func executar(ctx context.Context, args []string) error {
	if len(args) == 0 {
		return errors.New(ajuda)
	}
	c, existe := comandos[args[0]]
	if !existe {
		return fmt.Errorf("comando desconhecido: %s\n\n%s", args[0], ajuda)
	}
	a, err := lerArgumentos(args[1:], c.posicionais, c.opcoes)
	if err != nil {
		return fmt.Errorf("%w\n\n%s", err, ajuda)
	}
	return c.executar(ctx, a)
}
