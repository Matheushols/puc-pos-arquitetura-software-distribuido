// Command laboratorio-importador loads a result file from the laboratory: laboratorio-importador <file.csv>
package main

import (
	"context"
	"errors"
	"fmt"
	"log/slog"
	"os"
	"path/filepath"

	"ordenha/comum/banco"
	"ordenha/comum/relogio"
	"ordenha/comum/servidor"
	"ordenha/laboratorio-importador/internal/armazenamento"
	"ordenha/laboratorio-importador/internal/leitor"
)

func main() {
	ctx, parar := servidor.Contexto()
	defer parar()
	if err := executar(ctx, os.Args[1:]); err != nil {
		slog.Error("importação recusada, nenhuma linha gravada", "erro", err)
		os.Exit(1)
	}
}

func executar(ctx context.Context, argumentos []string) error {
	if len(argumentos) != 1 {
		return errors.New("uso: laboratorio-importador <arquivo.csv>")
	}
	agora, err := relogio.DoAmbiente()
	if err != nil {
		return err
	}
	arquivo, err := os.Open(argumentos[0])
	if err != nil {
		return err
	}
	defer arquivo.Close()
	linhas, err := leitor.Abrir(arquivo)
	if err != nil {
		return err
	}
	pool, err := banco.Conectar(ctx)
	if err != nil {
		return err
	}
	defer pool.Close()
	importacao := armazenamento.Importacao{Pool: pool, Agora: agora}
	total, err := importacao.Importar(ctx, filepath.Base(argumentos[0]), linhas)
	if err != nil {
		return err
	}
	fmt.Printf("%d análises importadas de %s\n", total, filepath.Base(argumentos[0]))
	return nil
}
