// Package metricas counts the work of the ingestion and shows it in the format of Prometheus.
package metricas

import (
	"fmt"
	"net/http"
	"sync"
	"time"

	"pedal/servicos/comum/relogio"
	"pedal/servicos/ingestao/internal/lote"
)

// Metricas are only for the network of the platform.
type Metricas struct {
	agora relogio.Relogio

	mu                     sync.Mutex
	eventos, lotes, falhas int
	ultimoLote             time.Time
	eventosNoUltimo        int
	esperaDoUltimo         time.Duration
}

// Novas metrics, all at zero.
func Novas(agora relogio.Relogio) *Metricas { return &Metricas{agora: agora} }

// Gravado registers a microbatch.
func (m *Metricas) Gravado(eventos []lote.Evento) {
	m.mu.Lock()
	defer m.mu.Unlock()
	m.ultimoLote = m.agora()
	m.lotes++
	m.eventos += len(eventos)
	m.eventosNoUltimo = len(eventos)
	m.esperaDoUltimo = m.ultimoLote.Sub(eventos[0].RecebidoEm)
}

// Falhou registers an attempt that did not write.
func (m *Metricas) Falhou() {
	m.mu.Lock()
	defer m.mu.Unlock()
	m.falhas++
}

// Rotas has /metricas and /saude.
func (m *Metricas) Rotas(conectado func() bool) http.Handler {
	rotas := http.NewServeMux()
	rotas.HandleFunc("GET /metricas", m.mostrar)
	rotas.HandleFunc("GET /saude", func(w http.ResponseWriter, _ *http.Request) {
		if !conectado() {
			http.Error(w, "sem conexão com o broker", http.StatusServiceUnavailable)
			return
		}
		w.WriteHeader(http.StatusNoContent)
	})
	return rotas
}

func (m *Metricas) mostrar(w http.ResponseWriter, _ *http.Request) {
	m.mu.Lock()
	defer m.mu.Unlock()
	var instante int64
	if !m.ultimoLote.IsZero() {
		instante = m.ultimoLote.Unix()
	}
	w.Header().Set("Content-Type", "text/plain; version=0.0.4; charset=utf-8")
	_, _ = fmt.Fprintf(w, `# TYPE pedal_eventos_total counter
pedal_eventos_total %d
# TYPE pedal_microlotes_total counter
pedal_microlotes_total %d
# TYPE pedal_microlotes_falhas_total counter
pedal_microlotes_falhas_total %d
# TYPE pedal_ultimo_microlote_eventos gauge
pedal_ultimo_microlote_eventos %d
# TYPE pedal_ultimo_microlote_espera_segundos gauge
pedal_ultimo_microlote_espera_segundos %.3f
# TYPE pedal_ultimo_microlote_instante_segundos gauge
pedal_ultimo_microlote_instante_segundos %d
`, m.eventos, m.lotes, m.falhas, m.eventosNoUltimo, m.esperaDoUltimo.Seconds(), instante)
}
