// Command consulta serves the gold layer to the panel of the operation.
package main

import (
	"context"
	"errors"
	"fmt"
	"log/slog"
	"net/http"
	"os"
	"os/signal"
	"syscall"
	"time"

	"pedal/servicos/comum/lago"
	"pedal/servicos/comum/relogio"
	"pedal/servicos/comum/saude"
	"pedal/servicos/consulta/internal/api"
	"pedal/servicos/consulta/internal/ouro"
)

const endereco = ":8080"

func main() {
	ctx, parar := signal.NotifyContext(context.Background(), os.Interrupt, syscall.SIGTERM)
	defer parar()
	if err := comando(ctx, os.Args[1:]); err != nil {
		slog.Error("consulta", "erro", err)
		os.Exit(1)
	}
}

func comando(ctx context.Context, argumentos []string) error {
	if len(argumentos) == 0 {
		return servir(ctx)
	}
	switch argumentos[0] {
	case "saude":
		return saude.Verificar(endereco)
	case "extensoes":
		return lago.InstalarExtensoes(ctx)
	}
	return fmt.Errorf("comando desconhecido: %s", argumentos[0])
}

func servir(ctx context.Context) error {
	agora, err := relogio.DoAmbiente()
	if err != nil {
		return err
	}
	configuracao, err := lago.DoAmbiente()
	if err != nil {
		return err
	}
	camada, err := ouro.Abrir(ctx, configuracao)
	if err != nil {
		return err
	}
	defer func() { _ = camada.Fechar() }()

	rotas := api.API{Ouro: camada, Agora: agora, Docs: os.Getenv("DOCS")}.Rotas()
	servidor := &http.Server{Addr: endereco, Handler: rotas, ReadHeaderTimeout: 5 * time.Second}
	go func() {
		<-ctx.Done()
		prazo, cancelar := context.WithTimeout(context.Background(), 5*time.Second)
		defer cancelar()
		_ = servidor.Shutdown(prazo)
	}()
	slog.Info("consulta no ar", "endereco", endereco)
	if err := servidor.ListenAndServe(); !errors.Is(err, http.ErrServerClosed) {
		return err
	}
	return nil
}
