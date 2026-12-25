// Command simulador publishes the events of the bicycles, of the stations and of the app.
package main

import (
	"context"
	"errors"
	"flag"
	"fmt"
	"log/slog"
	"os"
	"os/signal"
	"strconv"
	"syscall"
	"time"

	"pedal/servicos/comum/relogio"
	"pedal/simulador/internal/cadastro"
	"pedal/simulador/internal/cenario"
	"pedal/simulador/internal/cidade"
	"pedal/simulador/internal/evento"
	"pedal/simulador/internal/publicador"
)

const uso = `uso:
  simulador                       eventos de um dia normal, até ser interrompido
  simulador reenviar [opções]     uma estação que volta de uma falha (--estacao, --eventos, --repetidos, --falha, --ate)
  simulador exemplo historico     8 semanas da Marco Zero e as 412 viagens abandonadas (seção 19)
  simulador exemplo manha         a Marco Zero às 07:50 e a viagem com um ponto no mar (seção 19)`

func main() {
	ctx, parar := signal.NotifyContext(context.Background(), os.Interrupt, syscall.SIGTERM)
	defer parar()
	if err := comando(ctx, os.Args[1:]); err != nil {
		slog.Error("simulador", "erro", err)
		os.Exit(1)
	}
}

type simulador struct {
	cadastro cadastro.Cadastro
	agora    relogio.Relogio
	*publicador.Publicador
}

func comando(ctx context.Context, argumentos []string) error {
	s, err := conectar()
	if err != nil {
		return err
	}
	defer s.Encerrar()
	switch {
	case len(argumentos) == 0:
		return s.viver(ctx)
	case argumentos[0] == "reenviar":
		return s.reenviar(argumentos[1:])
	case argumentos[0] == "exemplo" && len(argumentos) == 2:
		return s.exemplo(argumentos[1])
	}
	return errors.New(uso)
}

func conectar() (*simulador, error) {
	c, err := cadastro.Ler(os.Getenv("CADASTRO"))
	if err != nil {
		return nil, err
	}
	agora, err := relogio.DoAmbiente()
	if err != nil {
		return nil, err
	}
	p, err := publicador.Conectar(os.Getenv("MQTT_URL"))
	return &simulador{c, agora, p}, err
}

func (s *simulador) viver(ctx context.Context) error {
	bicicletas, errBicicletas := strconv.Atoi(os.Getenv("BICICLETAS"))
	estacoes, errEstacoes := strconv.Atoi(os.Getenv("ESTACOES"))
	if err := errors.Join(errBicicletas, errEstacoes); err != nil {
		return err
	}
	c, err := cidade.Nova(s.cadastro, bicicletas, estacoes, s.agora(), s.Publicar)
	if err != nil {
		return err
	}
	slog.Info("simulando", "bicicletas", bicicletas, "estacoes", estacoes)
	return c.Viver(ctx, s.agora)
}

func (s *simulador) reenviar(argumentos []string) error {
	opcoes := flag.NewFlagSet("reenviar", flag.ContinueOnError)
	estacao := opcoes.String("estacao", "marco-zero", "nome da estação no tópico")
	eventos := opcoes.Int("eventos", 3200, "eventos enviados na volta")
	repetidos := opcoes.Int("repetidos", 1140, "quantos deles já tinham chegado antes da falha")
	falha := opcoes.Duration("falha", 160*time.Minute, "tempo sem conexão")
	ate := opcoes.String("ate", "", "fim da falha, como 2027-05-10T07:40:00-03:00 (vazio: agora)")
	if err := opcoes.Parse(argumentos); err != nil {
		return err
	}
	fim := s.agora()
	if *ate != "" {
		var err error
		if fim, err = time.Parse(time.RFC3339, *ate); err != nil {
			return err
		}
	}
	e, err := s.cadastro.Estacao(*estacao)
	if err != nil {
		return err
	}
	antes, volta, err := cenario.Reenvio{Estacao: e, Eventos: *eventos, Repetidos: *repetidos, Ate: fim, Falha: *falha}.Montar()
	if err != nil {
		return err
	}
	if err := errors.Join(s.PublicarTodos(antes), s.PublicarTodos(volta)); err != nil {
		return err
	}
	fmt.Printf("%s: %d eventos antes da falha e %d na volta, %d deles repetidos\n", *estacao, len(antes), len(volta), *repetidos)
	return nil
}

func (s *simulador) exemplo(nome string) error {
	montar := map[string]func(cadastro.Cadastro) ([]evento.Evento, error){"historico": cenario.Historico, "manha": cenario.Manha}[nome]
	if montar == nil {
		return errors.New(uso)
	}
	lista, err := montar(s.cadastro)
	if err != nil {
		return err
	}
	if err := s.PublicarTodos(lista); err != nil {
		return err
	}
	fmt.Printf("exemplo %s: %d eventos publicados\n", nome, len(lista))
	return nil
}
