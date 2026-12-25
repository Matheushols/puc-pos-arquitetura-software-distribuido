// Package mqtt receives the messages of the bicycles, stations and app.
package mqtt

import (
	"errors"
	"log/slog"
	"time"

	paho "github.com/eclipse/paho.mqtt.golang"

	"pedal/servicos/comum/relogio"
	"pedal/servicos/ingestao/internal/lote"
)

const (
	topicos          = "pedal/#"
	peloMenosUmaVez  = 1
	tempoDeConexao   = 10 * time.Second
	esperaAoEncerrar = 500 // milliseconds, so that the last confirmations leave
)

// Configuracao of the broker.
type Configuracao struct{ URL, Usuario, Senha string }

// Assinante keeps the subscription.
type Assinante struct{ cliente paho.Client }

// Assinar connects with a persistent session: while the ingestion is down, the broker keeps the messages.
func Assinar(c Configuracao, agora relogio.Relogio, receber func(lote.Evento)) (*Assinante, error) {
	tratar := func(_ paho.Client, m paho.Message) {
		receber(lote.Evento{Topico: m.Topic(), Payload: m.Payload(), RecebidoEm: agora(), Confirmar: m.Ack})
	}
	opcoes := paho.NewClientOptions().AddBroker(c.URL).SetUsername(c.Usuario).SetPassword(c.Senha).
		SetClientID("ingestao").SetCleanSession(false).
		// The confirmation is given by the microbatch, after the write.
		SetAutoAckDisabled(true).
		SetDefaultPublishHandler(tratar).
		SetConnectTimeout(tempoDeConexao).SetMaxReconnectInterval(tempoDeConexao).
		SetConnectionLostHandler(func(_ paho.Client, err error) { slog.Warn("conexão com o broker perdida", "erro", err) }).
		SetOnConnectHandler(func(cliente paho.Client) {
			if t := cliente.Subscribe(topicos, peloMenosUmaVez, tratar); t.Wait() && t.Error() != nil {
				slog.Error("assinatura recusada", "erro", t.Error())
				return
			}
			slog.Info("assinando", "topicos", topicos)
		})
	cliente := paho.NewClient(opcoes)
	t := cliente.Connect()
	if !t.WaitTimeout(tempoDeConexao) {
		return nil, errors.New("o broker não respondeu")
	}
	return &Assinante{cliente}, t.Error()
}

// Conectado says if the messages are arriving.
func (a *Assinante) Conectado() bool { return a.cliente.IsConnectionOpen() }

// Encerrar disconnects and keeps the session in the broker.
func (a *Assinante) Encerrar() { a.cliente.Disconnect(esperaAoEncerrar) }
