// Package cidade simulates a normal day: bicycles and stations sending events all the time, with the problems of real life.
package cidade

import (
	"container/heap"
	"context"
	"fmt"
	"math/rand/v2"
	"time"

	"pedal/servicos/comum/relogio"
	"pedal/simulador/internal/cadastro"
	"pedal/simulador/internal/evento"
)

const (
	viagensPorDia      = 18_000
	intervaloEstado    = time.Minute
	intervaloBateria   = 5 * time.Minute
	intervaloGPS       = 30 * time.Second
	chanceAbandono     = 0.01
	chanceGPSErrado    = 0.005
	chanceRepeticao    = 0.01
	chanceDefeito      = 0.002
	chanceAssinante    = 0.6
	consumoPorViagem   = 6 // % of the battery
	temperaturaNormal  = 34.0
	temperaturaCritica = 58.0
)

// pesos of each hour of the day in the number of trips, with peaks on the way to work and back.
var pesos = [24]float64{.2, .1, .1, .1, .3, 1, 2.2, 3, 2.6, 1.2, .8, .9, 1.2, 1, .8, .9, 1.6, 2.9, 2.7, 1.5, .9, .6, .4, .3}

type estacao struct {
	cadastro.Estacao
	bicicletas []*bicicleta
}

type bicicleta struct {
	cadastro.Bicicleta
	bateria  int
	defeitos bool
	quente   bool
}

// Cidade has the state of everything and the list of what happens next.
type Cidade struct {
	sorte    *rand.Rand
	estacoes []*estacao
	agenda   agenda
	publicar func(evento.Evento) error
	viagens  int
	prefixo  string
}

// Nova city, with the bicycles spread over the stations.
func Nova(c cadastro.Cadastro, bicicletas, estacoes int, inicio time.Time, publicar func(evento.Evento) error) (*Cidade, error) {
	if estacoes < 2 || estacoes > len(c.Estacoes) || bicicletas < 1 || bicicletas > len(c.Bicicletas) {
		return nil, fmt.Errorf("use de 2 a %d estações e de 1 a %d bicicletas", len(c.Estacoes), len(c.Bicicletas))
	}
	semente := uint64(inicio.UnixNano())
	cidade := &Cidade{sorte: rand.New(rand.NewPCG(semente, 1)), publicar: publicar, prefixo: inicio.UTC().Format("20060102150405")}
	for _, e := range c.Estacoes[:estacoes] {
		cidade.estacoes = append(cidade.estacoes, &estacao{Estacao: e})
	}
	// The first bicycles are electric: the shuffle spreads them over all the stations.
	for n, i := range cidade.sorte.Perm(bicicletas) {
		b := &bicicleta{Bicicleta: c.Bicicletas[i], bateria: 40 + cidade.sorte.IntN(60), quente: cidade.sorte.Float64() < 0.002}
		cidade.guardar(cidade.estacoes[n%estacoes], b)
		if b.Eletrica {
			cidade.repetir(inicio.Add(cidade.ate(intervaloBateria)), intervaloBateria, func(em time.Time) error { return cidade.medirBateria(b, em) })
		}
	}
	for _, e := range cidade.estacoes {
		cidade.repetir(inicio.Add(cidade.ate(intervaloEstado)), intervaloEstado, func(em time.Time) error { return cidade.informar(e, em) })
	}
	cidade.agendar(inicio, cidade.proximaViagem)
	return cidade, nil
}

// Viver runs until the context ends, each event at its time.
func (c *Cidade) Viver(ctx context.Context, agora func() time.Time) error {
	for c.agenda.Len() > 0 {
		if espera := c.agenda[0].em.Sub(agora()); espera > 0 {
			select {
			case <-ctx.Done():
				return nil
			case <-time.After(espera):
			}
		} else if ctx.Err() != nil {
			return nil
		}
		if err := c.passo(); err != nil {
			return err
		}
	}
	return nil
}

func (c *Cidade) passo() error {
	t := heap.Pop(&c.agenda).(tarefa)
	return t.fazer(t.em)
}

func (c *Cidade) agendar(em time.Time, fazer func(time.Time) error) {
	heap.Push(&c.agenda, tarefa{em, fazer})
}

func (c *Cidade) repetir(em time.Time, intervalo time.Duration, fazer func(time.Time) error) {
	c.agendar(em, func(em time.Time) error {
		c.repetir(em.Add(intervalo), intervalo, fazer)
		return fazer(em)
	})
}

func (c *Cidade) ate(limite time.Duration) time.Duration {
	return time.Duration(c.sorte.Int64N(int64(limite)))
}

// enviar publishes, and sometimes publishes twice, as an equipment that did not receive the confirmation.
func (c *Cidade) enviar(e evento.Evento) error {
	if c.sorte.Float64() < chanceRepeticao {
		if err := c.publicar(e); err != nil {
			return err
		}
	}
	return c.publicar(e)
}

func (c *Cidade) informar(e *estacao, em time.Time) error {
	return c.enviar(evento.Estado(e.Slug, em, len(e.bicicletas), max(e.Docas-len(e.bicicletas), 0)))
}

func (c *Cidade) medirBateria(b *bicicleta, em time.Time) error {
	if !b.EnviaTemperatura {
		return c.enviar(evento.Bateria(b.ID, em, b.bateria, nil))
	}
	temperatura := temperaturaNormal
	if b.quente {
		temperatura = temperaturaCritica
	}
	temperatura += float64(c.sorte.IntN(20)) / 10
	return c.enviar(evento.Bateria(b.ID, em, b.bateria, &temperatura))
}

// proximaViagem starts a trip and schedules the next one: more at 07:00 than at 03:00.
func (c *Cidade) proximaViagem(em time.Time) error {
	soma := 0.0
	for _, p := range pesos {
		soma += p
	}
	porSegundo := viagensPorDia * pesos[em.In(relogio.Recife).Hour()] / soma / 3600
	c.agendar(em.Add(time.Duration(c.sorte.ExpFloat64()/porSegundo*float64(time.Second))), c.proximaViagem)

	origem, destino := c.estacoes[c.sorte.IntN(len(c.estacoes))], c.estacoes[c.sorte.IntN(len(c.estacoes))]
	if origem == destino || len(origem.bicicletas) == 0 {
		return nil
	}
	return c.viajar(origem, destino, em)
}

func (c *Cidade) viajar(origem, destino *estacao, inicio time.Time) error {
	b := origem.bicicletas[0]
	origem.bicicletas = origem.bicicletas[1:]
	c.viagens++
	id := fmt.Sprintf("v%s-%d", c.prefixo, c.viagens)
	plano := "avulso"
	if c.sorte.Float64() < chanceAssinante {
		plano = "assinante"
	}
	if err := c.enviar(evento.Retirada(origem.Slug, inicio, id, b.ID)); err != nil {
		return err
	}
	// The app would calculate the pseudonym from the account: here there is no person.
	if err := c.enviar(evento.Vinculo(inicio, id, fmt.Sprintf("u%06d", c.sorte.IntN(60_000)), plano)); err != nil {
		return err
	}
	de, para := local(origem), local(destino)
	velocidade := 11 + 5*c.sorte.Float64()
	duracao := max(time.Duration(de.Distancia(para)*1.2/velocidade*float64(time.Hour)), 3*time.Minute)
	abandono := time.Duration(-1)
	if c.sorte.Float64() < chanceAbandono {
		abandono = duracao / 2
	}
	c.seguir(trajeto{id, b, de, para, inicio, duracao, abandono, destino}, inicio.Add(c.ate(intervaloGPS)))
	return nil
}

type trajeto struct {
	id                string
	bicicleta         *bicicleta
	de, para          evento.Posicao
	inicio            time.Time
	duracao, abandono time.Duration
	destino           *estacao
}

// seguir sends a point and schedules the next one, until the return or a while after the person left the bicycle.
func (c *Cidade) seguir(t trajeto, em time.Time) {
	if fim := t.inicio.Add(t.duracao); t.abandono < 0 && em.After(fim) {
		c.agendar(fim, func(em time.Time) error { return c.devolver(t, em) })
		return
	}
	if t.abandono >= 0 && em.Sub(t.inicio) > t.abandono+15*time.Minute {
		// The team brings the bicycle back later.
		c.agendar(em.Add(6*time.Hour), func(time.Time) error { c.guardar(t.destino, t.bicicleta); return nil })
		return
	}
	c.agendar(em, func(em time.Time) error {
		c.seguir(t, em.Add(intervaloGPS))
		return c.enviar(evento.GPS(t.bicicleta.ID, em, t.id, c.posicao(t, em)))
	})
}

func (c *Cidade) posicao(t trajeto, em time.Time) evento.Posicao {
	andado := em.Sub(t.inicio)
	if t.abandono >= 0 {
		andado = min(andado, t.abandono)
	}
	p := t.de.Ate(t.para, float64(andado)/float64(t.duracao)).Mover(c.ruido(), c.ruido())
	if c.sorte.Float64() < chanceGPSErrado {
		p = p.Mover(0, 3+3*c.sorte.Float64()) // in the sea
	}
	return p
}

// ruido of the GPS: about 3 meters.
func (c *Cidade) ruido() float64 { return 0.003 * c.sorte.NormFloat64() }

func (c *Cidade) devolver(t trajeto, em time.Time) error {
	b := t.bicicleta
	if b.Eletrica {
		if b.bateria -= consumoPorViagem; b.bateria < 5 {
			b.bateria = 100 // changed by the team
		}
	}
	c.guardar(t.destino, b)
	if err := c.enviar(evento.Devolucao(t.destino.Slug, em, t.id, b.ID)); err != nil {
		return err
	}
	if c.sorte.Float64() < chanceDefeito {
		return c.enviar(evento.Defeito(em, b.ID, []string{"freio", "corrente", "pneu", "selim"}[c.sorte.IntN(4)]))
	}
	return nil
}

// guardar uses the next station with a free dock when this one is full.
func (c *Cidade) guardar(e *estacao, b *bicicleta) {
	for i, candidata := range c.estacoes {
		if candidata == e {
			for n := range c.estacoes {
				if livre := c.estacoes[(i+n)%len(c.estacoes)]; len(livre.bicicletas) < livre.Docas {
					livre.bicicletas = append(livre.bicicletas, b)
					return
				}
			}
		}
	}
	e.bicicletas = append(e.bicicletas, b)
}

func local(e *estacao) evento.Posicao {
	return evento.Posicao{Latitude: e.Latitude, Longitude: e.Longitude}
}

type tarefa struct {
	em    time.Time
	fazer func(time.Time) error
}

// agenda is a heap: the next task is always the first.
type agenda []tarefa

func (a agenda) Len() int           { return len(a) }
func (a agenda) Less(i, j int) bool { return a[i].em.Before(a[j].em) }
func (a agenda) Swap(i, j int)      { a[i], a[j] = a[j], a[i] }

// Push is used by the heap.
func (a *agenda) Push(x any) { *a = append(*a, x.(tarefa)) }

// Pop is used by the heap.
func (a *agenda) Pop() any {
	ultima := (*a)[len(*a)-1]
	*a = (*a)[:len(*a)-1]
	return ultima
}
