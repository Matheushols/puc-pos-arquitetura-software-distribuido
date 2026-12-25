package lote

import (
	"context"
	"errors"
	"sync"
	"testing"
	"time"
)

type gravadorFalso struct {
	mu     sync.Mutex
	falhas int
	lotes  [][]Evento
}

func (g *gravadorFalso) Gravar(_ context.Context, _ string, eventos []Evento) error {
	g.mu.Lock()
	defer g.mu.Unlock()
	if g.falhas > 0 {
		g.falhas--
		return errors.New("lago fora do ar")
	}
	g.lotes = append(g.lotes, eventos)
	return nil
}

func (g *gravadorFalso) tamanhos() (tamanhos []int) {
	g.mu.Lock()
	defer g.mu.Unlock()
	for _, l := range g.lotes {
		tamanhos = append(tamanhos, len(l))
	}
	return tamanhos
}

type semObservador struct{}

func (semObservador) Gravado([]Evento) {}
func (semObservador) Falhou()          {}

type cena struct {
	gravador    *gravadorFalso
	confirmados chan int
	acumulador  *Acumulador
	parar       func()
}

func iniciar(t *testing.T, limites Limites, falhas int) cena {
	t.Helper()
	c := cena{gravador: &gravadorFalso{falhas: falhas}, confirmados: make(chan int, 100)}
	c.acumulador = Novo(limites, c.gravador, semObservador{})
	ctx, cancelar := context.WithCancel(context.Background())
	terminou := make(chan struct{})
	go func() { c.acumulador.Executar(ctx); close(terminou) }()
	c.parar = func() { cancelar(); <-terminou }
	t.Cleanup(c.parar)
	return c
}

func (c cena) enviar(quantos int) {
	for i := range quantos {
		c.acumulador.Adicionar(Evento{RecebidoEm: time.Now(), Confirmar: func() { c.confirmados <- i }})
	}
}

func esperar(t *testing.T, condicao func() bool) {
	t.Helper()
	for limite := time.Now().Add(3 * time.Second); time.Now().Before(limite); time.Sleep(5 * time.Millisecond) {
		if condicao() {
			return
		}
	}
	t.Fatal("não aconteceu a tempo")
}

func TestFechaPorTamanho(t *testing.T) {
	c := iniciar(t, Limites{Tempo: time.Hour, Eventos: 3}, 0)
	c.enviar(7)
	esperar(t, func() bool { return len(c.confirmados) == 6 })
	if lotes := c.gravador.tamanhos(); len(lotes) != 2 || lotes[0] != 3 || lotes[1] != 3 {
		t.Fatalf("lotes = %v", lotes)
	}
}

func TestFechaPorTempo(t *testing.T) {
	c := iniciar(t, Limites{Tempo: 20 * time.Millisecond, Eventos: 100}, 0)
	c.enviar(2)
	esperar(t, func() bool { return len(c.confirmados) == 2 })
}

func TestSoConfirmaDepoisDeGravar(t *testing.T) {
	c := iniciar(t, Limites{Tempo: time.Hour, Eventos: 2, Espera: 50 * time.Millisecond}, 2)
	c.enviar(2)
	time.Sleep(20 * time.Millisecond)
	if len(c.confirmados) != 0 {
		t.Fatal("confirmou um microlote que não foi gravado")
	}
	esperar(t, func() bool { return len(c.confirmados) == 2 })
	if lotes := c.gravador.tamanhos(); len(lotes) != 1 {
		t.Fatalf("lotes = %v", lotes)
	}
}

func TestGravaOQueSobrouAoEncerrar(t *testing.T) {
	c := iniciar(t, Limites{Tempo: time.Hour, Eventos: 100}, 0)
	c.enviar(5)
	c.parar()
	if len(c.confirmados) != 5 {
		t.Fatalf("confirmados = %d", len(c.confirmados))
	}
}
