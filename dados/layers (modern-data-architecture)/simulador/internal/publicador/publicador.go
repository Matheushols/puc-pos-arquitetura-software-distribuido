// Package publicador sends the events, each group with its own MQTT user.
package publicador

import (
	"errors"
	"fmt"
	"os"
	"strings"
	"time"

	paho "github.com/eclipse/paho.mqtt.golang"

	"pedal/simulador/internal/evento"
)

const (
	peloMenosUmaVez = 1
	tempo           = 30 * time.Second
	// emAndamento limits the messages without confirmation, so that the broker is not flooded.
	emAndamento = 500
)

// Publicador has one connection for each group.
type Publicador struct {
	clientes  map[evento.Grupo]paho.Client
	pendentes []paho.Token
}

// Conectar opens the connections. The passwords are in MQTT_<GROUP>_SENHA.
func Conectar(url string) (*Publicador, error) {
	p := &Publicador{clientes: map[evento.Grupo]paho.Client{}}
	for _, grupo := range []evento.Grupo{evento.Bicicletas, evento.Estacoes, evento.App} {
		opcoes := paho.NewClientOptions().AddBroker(url).SetUsername(string(grupo)).
			SetPassword(os.Getenv("MQTT_" + strings.ToUpper(string(grupo)) + "_SENHA")).
			SetClientID(fmt.Sprintf("simulador-%s-%d", grupo, time.Now().UnixNano()))
		cliente := paho.NewClient(opcoes)
		if t := cliente.Connect(); !t.WaitTimeout(tempo) || t.Error() != nil {
			return nil, fmt.Errorf("conectar %s: %w", grupo, errors.Join(t.Error(), errSemResposta(t)))
		}
		p.clientes[grupo] = cliente
	}
	return p, nil
}

func errSemResposta(t paho.Token) error {
	if t.Error() == nil {
		return errors.New("o broker não respondeu")
	}
	return nil
}

// Publicar sends the event with QoS 1.
func (p *Publicador) Publicar(e evento.Evento) error {
	p.pendentes = append(p.pendentes, p.clientes[e.Grupo].Publish(e.Topico, peloMenosUmaVez, false, e.Payload))
	if len(p.pendentes) >= emAndamento {
		return p.Esperar()
	}
	return nil
}

// PublicarTodos sends the events and waits for the confirmations.
func (p *Publicador) PublicarTodos(eventos []evento.Evento) error {
	for _, e := range eventos {
		if err := p.Publicar(e); err != nil {
			return err
		}
	}
	return p.Esperar()
}

// Esperar waits until the broker has confirmed everything.
func (p *Publicador) Esperar() error {
	pendentes := p.pendentes
	p.pendentes = p.pendentes[:0]
	for _, t := range pendentes {
		if !t.WaitTimeout(tempo) {
			return errors.New("o broker não confirmou a tempo")
		}
		if t.Error() != nil {
			return t.Error()
		}
	}
	return nil
}

// Encerrar closes the connections.
func (p *Publicador) Encerrar() {
	for _, c := range p.clientes {
		c.Disconnect(250)
	}
}
