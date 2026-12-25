// Command ingestao receives the events by MQTT and writes them in the bronze layer, in microbatches.
package main

import (
	"context"
	"errors"
	"fmt"
	"log/slog"
	"net/http"
	"os"
	"os/signal"
	"strconv"
	"syscall"
	"time"

	"pedal/servicos/comum/lago"
	"pedal/servicos/comum/relogio"
	"pedal/servicos/comum/saude"
	"pedal/servicos/ingestao/internal/bronze"
	"pedal/servicos/ingestao/internal/lote"
	"pedal/servicos/ingestao/internal/metricas"
	"pedal/servicos/ingestao/internal/mqtt"
)

const endereco = ":8081"

func main() {
	ctx, parar := signal.NotifyContext(context.Background(), os.Interrupt, syscall.SIGTERM)
	defer parar()
	if err := comando(ctx, os.Args[1:]); err != nil {
		slog.Error("ingestao", "erro", err)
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
	limites, err := limitesDoAmbiente()
	if err != nil {
		return err
	}
	agora, err := relogio.DoAmbiente()
	if err != nil {
		return err
	}
	configuracao, err := lago.DoAmbiente()
	if err != nil {
		return err
	}
	camada, err := bronze.Abrir(ctx, configuracao)
	if err != nil {
		return err
	}
	defer func() { _ = camada.Fechar() }()

	medidas := metricas.Novas(agora)
	acumulador := lote.Novo(limites, camada, medidas)
	assinante, err := mqtt.Assinar(mqtt.Configuracao{
		URL: os.Getenv("MQTT_URL"), Usuario: os.Getenv("MQTT_USUARIO"), Senha: os.Getenv("MQTT_SENHA"),
	}, agora, acumulador.Adicionar)
	if err != nil {
		return fmt.Errorf("mqtt: %w", err)
	}
	// After the last microbatch, so that its confirmations can leave.
	defer assinante.Encerrar()

	servidor := &http.Server{Addr: endereco, Handler: medidas.Rotas(assinante.Conectado), ReadHeaderTimeout: 5 * time.Second}
	falha := make(chan error, 1)
	go func() { falha <- servidor.ListenAndServe() }()
	defer func() { _ = servidor.Close() }()

	trabalho, cancelar := context.WithCancel(ctx)
	defer cancelar()
	go func() {
		select {
		case err := <-falha:
			falha <- err
			cancelar()
		case <-trabalho.Done():
		}
	}()
	acumulador.Executar(trabalho)
	if ctx.Err() == nil {
		return <-falha
	}
	return nil
}

func limitesDoAmbiente() (lote.Limites, error) {
	segundos, errTempo := strconv.Atoi(os.Getenv("LOTE_SEGUNDOS"))
	eventos, errEventos := strconv.Atoi(os.Getenv("LOTE_MAX_EVENTOS"))
	if errTempo != nil || errEventos != nil || segundos < 1 || eventos < 1 {
		return lote.Limites{}, errors.New("LOTE_SEGUNDOS e LOTE_MAX_EVENTOS precisam ser números maiores que zero")
	}
	return lote.Limites{Tempo: time.Duration(segundos) * time.Second, Eventos: eventos, Espera: 5 * time.Second}, nil
}
