// Package evento builds the messages exactly as the equipment sends them.
package evento

import (
	"crypto/sha256"
	"encoding/hex"
	"encoding/json"
	"fmt"
	"math"
	"time"
)

// Grupo is the kind of equipment. Each one has its own MQTT user.
type Grupo string

// The three groups that publish.
const (
	Bicicletas Grupo = "bicicletas"
	Estacoes   Grupo = "estacoes"
	App        Grupo = "app"
)

// Evento is a message ready to publish.
type Evento struct {
	Grupo   Grupo
	Topico  string
	Em      time.Time
	Payload []byte
}

// Campos of the payload.
type Campos map[string]any

// Novo creates an event. The same origin, type and instant always give the same evento_id, as in the memory of the equipment (RN01).
func Novo(grupo Grupo, origem, tipo string, em time.Time, campos Campos) Evento {
	topico := fmt.Sprintf("pedal/%s/%s/%s", grupo, origem, tipo)
	completos := Campos{"evento_id": identificar(topico, em, campos["viagem_id"]), "ocorrido_em": em.Format(time.RFC3339Nano)}
	for nome, valor := range campos {
		completos[nome] = valor
	}
	payload, err := json.Marshal(completos)
	if err != nil {
		panic(err) // only numbers, texts and booleans
	}
	return Evento{grupo, topico, em, payload}
}

func identificar(topico string, em time.Time, viagem any) string {
	soma := sha256.Sum256(fmt.Appendf(nil, "%s|%d|%v", topico, em.UnixNano(), viagem))
	return hex.EncodeToString(soma[:16])
}

// Estado of a station.
func Estado(estacao string, em time.Time, bicicletas, vagas int) Evento {
	return Novo(Estacoes, estacao, "estado", em, Campos{"bicicletas": bicicletas, "vagas": vagas, "energia": "rede"})
}

// Retirada of a bicycle at a dock.
func Retirada(estacao string, em time.Time, viagem, bicicleta string) Evento {
	return Novo(Estacoes, estacao, "retirada", em, Campos{"viagem_id": viagem, "bicicleta_id": bicicleta})
}

// Devolucao of a bicycle at a dock.
func Devolucao(estacao string, em time.Time, viagem, bicicleta string) Evento {
	return Novo(Estacoes, estacao, "devolucao", em, Campos{"viagem_id": viagem, "bicicleta_id": bicicleta})
}

// GPS of a bicycle in a trip. The equipment does not know who is riding.
func GPS(bicicleta string, em time.Time, viagem string, p Posicao) Evento {
	return Novo(Bicicletas, bicicleta, "gps", em, Campos{"viagem_id": viagem, "latitude": arredondar(p.Latitude), "longitude": arredondar(p.Longitude)})
}

// Vinculo comes from the app and links the trip to the pseudonym of the person.
func Vinculo(em time.Time, viagem, pseudonimo, plano string) Evento {
	return Novo(App, "app", "viagem", em, Campos{"viagem_id": viagem, "usuario_pseudonimo": pseudonimo, "plano": plano})
}

// Defeito reported by a person in the app.
func Defeito(em time.Time, bicicleta, descricao string) Evento {
	return Novo(App, "app", "defeito", em, Campos{"bicicleta_id": bicicleta, "descricao": descricao})
}

// Bateria of an electric bicycle. The temperature is nil in the old lot.
func Bateria(bicicleta string, em time.Time, nivel int, temperatura *float64) Evento {
	campos := Campos{"nivel_pct": nivel}
	if temperatura != nil {
		campos["temperatura_bateria_c"] = *temperatura
	}
	return Novo(Bicicletas, bicicleta, "bateria", em, campos)
}

// Posicao in degrees.
type Posicao struct{ Latitude, Longitude float64 }

const kmPorGrau = 111.195

// Ate returns the position at a fraction of the way to the destination.
func (p Posicao) Ate(destino Posicao, fracao float64) Posicao {
	return Posicao{p.Latitude + (destino.Latitude-p.Latitude)*fracao, p.Longitude + (destino.Longitude-p.Longitude)*fracao}
}

// Mover returns the position after some km to the north and to the east.
func (p Posicao) Mover(norte, leste float64) Posicao {
	return Posicao{p.Latitude + norte/kmPorGrau, p.Longitude + leste/(kmPorGrau*math.Cos(p.Latitude*math.Pi/180))}
}

// Distancia in km. In a city the plane is precise enough.
func (p Posicao) Distancia(q Posicao) float64 {
	return kmPorGrau * math.Hypot(q.Latitude-p.Latitude, (q.Longitude-p.Longitude)*math.Cos(p.Latitude*math.Pi/180))
}

func arredondar(grau float64) float64 { return math.Round(grau*1e6) / 1e6 }
