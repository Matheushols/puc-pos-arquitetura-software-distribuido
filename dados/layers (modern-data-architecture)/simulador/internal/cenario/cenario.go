// Package cenario builds the events of the example of section 19 of the README, always the same.
package cenario

import (
	"fmt"
	"time"

	"pedal/servicos/comum/relogio"
	"pedal/simulador/internal/cadastro"
	"pedal/simulador/internal/evento"
)

func segunda(hora, minuto, segundo int) time.Time {
	return time.Date(2027, 5, 10, hora, minuto, segundo, 0, relogio.Recife)
}

const (
	semanas        = 8
	retiradas      = 149 // 0.62 per minute in 8 x 30 minutes
	devolucoes     = 62  // 0.26 per minute
	abandonadas    = 412
	abandonoCurto  = 371 // end in up to 60 minutes by the new rule
	pontosDaViagem = 44
	pontoNoMar     = 41 // 08:12:30
)

// Historico has the last 8 Mondays of Marco Zero, for the forecast, and the 412 abandoned trips of the 30 days before the example.
func Historico(c cadastro.Cadastro) ([]evento.Evento, error) {
	marcoZero, err := c.Estacao("marco-zero")
	if err != nil {
		return nil, err
	}
	derby, err := c.Estacao("derby-1")
	if err != nil {
		return nil, err
	}
	var eventos []evento.Evento
	for n := range retiradas {
		eventos = append(eventos, viagem(fmt.Sprintf("mz-saida-%d", n), naFaixa(n), 40*time.Minute, marcoZero, derby)...)
	}
	for n := range devolucoes {
		eventos = append(eventos, viagem(fmt.Sprintf("mz-chegada-%d", n), naFaixa(n).Add(-10*time.Minute), 10*time.Minute, derby, marcoZero)...)
	}
	for n := range abandonadas {
		eventos = append(eventos, abandonada(n, derby)...)
	}
	return eventos, nil
}

// naFaixa spreads the trips over the Mondays, between 07:30 and 08:00.
func naFaixa(n int) time.Time {
	return segunda(7, 30, 0).AddDate(0, 0, -7*(1+n%semanas)).Add(time.Duration(n/semanas) * 90 * time.Second)
}

func viagem(id string, inicio time.Time, duracao time.Duration, de, para cadastro.Estacao) []evento.Evento {
	bicicleta := "B2000"
	eventos := abertura(id, inicio, de, bicicleta, "assinante")
	origem, destino := posicao(de), posicao(para)
	for passo := range 5 {
		fracao := float64(passo) / 4
		eventos = append(eventos, evento.GPS(bicicleta, inicio.Add(time.Duration(fracao*float64(duracao))), id, origem.Ate(destino, fracao)))
	}
	return append(eventos, evento.Devolucao(para.Slug, inicio.Add(duracao), id, bicicleta))
}

// abandonada stops moving after 30 minutes, or 80, and is never returned.
func abandonada(n int, de cadastro.Estacao) []evento.Evento {
	id, bicicleta := fmt.Sprintf("abandonada-%d", n), "B2001"
	inicio := time.Date(2027, 4, 10, 9, n%60, 0, 0, relogio.Recife).AddDate(0, 0, n%30)
	emMovimento := 30
	if n >= abandonoCurto {
		emMovimento = 80
	}
	eventos := abertura(id, inicio, de, bicicleta, "avulso")
	for minuto := 0; minuto <= emMovimento+10; minuto += 10 {
		local := posicao(de).Mover(0.1*float64(min(minuto, emMovimento)), 0)
		eventos = append(eventos, evento.GPS(bicicleta, inicio.Add(time.Duration(minuto)*time.Minute), id, local))
	}
	return eventos
}

func abertura(id string, inicio time.Time, de cadastro.Estacao, bicicleta, plano string) []evento.Evento {
	return []evento.Evento{
		evento.Retirada(de.Slug, inicio, id, bicicleta),
		evento.Vinculo(inicio, id, "pseudonimo-"+id, plano),
	}
}

// Manha has the state of Marco Zero at 07:50 and the trip to Boa Vista with one GPS point in the sea.
func Manha(c cadastro.Cadastro) ([]evento.Evento, error) {
	marcoZero, err := c.Estacao("marco-zero")
	if err != nil {
		return nil, err
	}
	boaVista, err := c.Estacao("boa-vista")
	if err != nil {
		return nil, err
	}
	const id, bicicleta = "marco-zero-boa-vista", "B0007"
	inicio := segunda(7, 52, 0)
	eventos := append([]evento.Evento{evento.Estado(marcoZero.Slug, segunda(7, 50, 0), 9, marcoZero.Docas-9)}, abertura(id, inicio, marcoZero, bicicleta, "avulso")...)
	var anterior evento.Posicao
	for n := range pontosDaViagem {
		local := noCaminho(posicao(marcoZero), posicao(boaVista), float64(n)/(pontosDaViagem-1))
		if n == pontoNoMar {
			local = anterior.Mover(0, 2.7)
		}
		eventos = append(eventos, evento.GPS(bicicleta, inicio.Add(time.Duration(n)*30*time.Second), id, local))
		anterior = local
	}
	return append(eventos, evento.Devolucao(boaVista.Slug, inicio.Add(22*time.Minute), id, bicicleta)), nil
}

// noCaminho goes around the river: about 2.7 km between two points that are 2 km apart.
func noCaminho(de, para evento.Posicao, fracao float64) evento.Posicao {
	desvio := de.Ate(para, 0.5).Mover(0.89, 0)
	if fracao < 0.5 {
		return de.Ate(desvio, fracao*2)
	}
	return desvio.Ate(para, fracao*2-1)
}

func posicao(e cadastro.Estacao) evento.Posicao {
	return evento.Posicao{Latitude: e.Latitude, Longitude: e.Longitude}
}

// Reenvio is what a station sends when its connection comes back.
type Reenvio struct {
	Estacao            cadastro.Estacao
	Eventos, Repetidos int
	Ate                time.Time
	Falha              time.Duration
}

// Montar returns what had arrived before the failure and what the station sends when it comes back, with both parts together.
func (r Reenvio) Montar() (antes, volta []evento.Evento, err error) {
	if r.Repetidos < 0 || r.Eventos <= r.Repetidos {
		return nil, nil, fmt.Errorf("--eventos precisa ser maior que --repetidos")
	}
	intervalo := r.Falha / time.Duration(r.Eventos-r.Repetidos)
	for n := range r.Eventos {
		// The last one is at the end of the failure.
		em := r.Ate.Add(-intervalo * time.Duration(r.Eventos-1-n))
		bicicletas := 9 + n%4
		volta = append(volta, evento.Estado(r.Estacao.Slug, em, bicicletas, r.Estacao.Docas-bicicletas))
	}
	return volta[:r.Repetidos], volta, nil
}
