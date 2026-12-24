// Command coleta-api receives the collections from the trucks.
package main

import (
	"errors"
	"log/slog"
	"os"

	"ordenha/coleta-api/internal/armazenamento"
	"ordenha/coleta-api/internal/coleta"
	"ordenha/coleta-api/internal/http"
	"ordenha/comum/banco"
	"ordenha/comum/relogio"
	"ordenha/comum/servidor"
)

func main() {
	executar := servir
	if len(os.Args) > 1 && os.Args[1] == "saude" {
		executar = servidor.Verificar
	}
	if err := executar(); err != nil {
		slog.Error("encerrado", "erro", err)
		os.Exit(1)
	}
}

func servir() error {
	senha := os.Getenv("COLETOR_SENHA")
	if senha == "" {
		return errors.New("COLETOR_SENHA não definida")
	}
	agora, err := relogio.DoAmbiente()
	if err != nil {
		return err
	}
	ctx, parar := servidor.Contexto()
	defer parar()
	pool, err := banco.Conectar(ctx)
	if err != nil {
		return err
	}
	defer pool.Close()
	registro := coleta.Registro{Repositorio: armazenamento.Repositorio{Pool: pool}, Agora: agora}
	return servidor.Servir(ctx, http.Rotas(registro, senha))
}
