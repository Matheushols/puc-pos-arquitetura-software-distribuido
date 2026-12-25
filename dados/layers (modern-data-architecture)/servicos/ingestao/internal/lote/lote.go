// Package lote groups the messages in microbatches, by time and by size.
package lote

import (
	"context"
	"log/slog"
	"time"
)

// Evento is a message as it arrived.
type Evento struct {
	Topico     string
	Payload    []byte
	RecebidoEm time.Time
	// Confirmar tells the broker that the message is safe. It is called only after the microbatch is written.
	Confirmar func()
}

// Gravador writes a whole microbatch or nothing.
type Gravador interface {
	Gravar(ctx context.Context, id string, eventos []Evento) error
}

// Observador follows the work of the accumulator.
type Observador interface {
	Gravado(eventos []Evento)
	Falhou()
}

// Limites say when a microbatch is closed.
type Limites struct {
	Tempo   time.Duration
	Eventos int
	// Espera between attempts when the lakehouse is not available.
	Espera time.Duration
}

// Acumulador receives the messages and writes the microbatches.
type Acumulador struct {
	limites    Limites
	gravador   Gravador
	observador Observador
	entrada    chan Evento
}

// Novo creates an accumulator. The channel holds a whole microbatch while the previous one is being written.
func Novo(limites Limites, gravador Gravador, observador Observador) *Acumulador {
	return &Acumulador{limites: limites, gravador: gravador, observador: observador, entrada: make(chan Evento, limites.Eventos)}
}

// Adicionar puts the message in the current microbatch.
func (a *Acumulador) Adicionar(e Evento) { a.entrada <- e }

// Executar works until the context ends, and then writes what is left.
func (a *Acumulador) Executar(ctx context.Context) {
	relogio := time.NewTicker(a.limites.Tempo)
	defer relogio.Stop()
	var atual []Evento
	fechar := func() {
		if len(atual) > 0 && a.gravar(ctx, atual) {
			atual = nil
		}
		relogio.Reset(a.limites.Tempo)
	}
	for {
		select {
		case e := <-a.entrada:
			if atual = append(atual, e); len(atual) >= a.limites.Eventos {
				fechar()
			}
		case <-relogio.C:
			fechar()
		case <-ctx.Done():
			a.encerrar(append(atual, a.pendentes()...))
			return
		}
	}
}

// gravar tries until it works. Meanwhile the broker keeps the messages that were not confirmed.
func (a *Acumulador) gravar(ctx context.Context, eventos []Evento) bool {
	id := identificar(eventos)
	for {
		err := a.gravador.Gravar(ctx, id, eventos)
		if err == nil {
			a.concluir(id, eventos)
			return true
		}
		if ctx.Err() != nil {
			return false
		}
		a.observador.Falhou()
		slog.Error("microlote não gravado: nova tentativa", "lote", id, "eventos", len(eventos), "erro", err)
		select {
		case <-ctx.Done():
			return false
		case <-time.After(a.limites.Espera):
		}
	}
}

// encerrar makes one last attempt. If it fails nothing is lost: without the confirmation, the broker sends everything again.
func (a *Acumulador) encerrar(eventos []Evento) {
	if len(eventos) == 0 {
		return
	}
	ctx, cancelar := context.WithTimeout(context.Background(), 20*time.Second)
	defer cancelar()
	id := identificar(eventos)
	if err := a.gravador.Gravar(ctx, id, eventos); err != nil {
		slog.Error("último microlote não gravado: o broker vai reenviar", "lote", id, "eventos", len(eventos), "erro", err)
		return
	}
	a.concluir(id, eventos)
}

func (a *Acumulador) concluir(id string, eventos []Evento) {
	for _, e := range eventos {
		e.Confirmar()
	}
	a.observador.Gravado(eventos)
	slog.Info("microlote gravado", "lote", id, "eventos", len(eventos))
}

func (a *Acumulador) pendentes() (eventos []Evento) {
	for {
		select {
		case e := <-a.entrada:
			eventos = append(eventos, e)
		default:
			return eventos
		}
	}
}

// identificar uses the instant of the first message, so the identifiers follow the order of arrival.
func identificar(eventos []Evento) string {
	return eventos[0].RecebidoEm.UTC().Format("20060102T150405.000000Z")
}
