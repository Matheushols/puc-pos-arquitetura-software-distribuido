// Package http exposes the collections to the trucks.
package http

import (
	"crypto/sha256"
	"crypto/subtle"
	"errors"
	nethttp "net/http"
	"time"

	"github.com/go-chi/chi/v5"
	"github.com/go-chi/chi/v5/middleware"
	"github.com/google/uuid"

	"ordenha/coleta-api/internal/coleta"
	"ordenha/comum/documentacao"
	"ordenha/comum/problema"
)

const usuarioColetor = "coletor"

type resposta struct {
	ID         uuid.UUID `json:"id"`
	RecebidaEm time.Time `json:"recebidaEm"`
	Avisos     []string  `json:"avisos"`
}

// Rotas builds the API. Every collection needs the collector's credential.
func Rotas(registro coleta.Registro, senha string) nethttp.Handler {
	r := chi.NewRouter()
	r.Use(middleware.Recoverer)
	documentacao.Publicar(r, "Ordenha - Coletas", Contrato)
	r.Get("/saude", func(w nethttp.ResponseWriter, _ *nethttp.Request) {
		problema.JSON(w, nethttp.StatusOK, map[string]string{"status": "UP"})
	})
	r.With(soColetor(senha)).Post("/coletas", receber(registro))
	return r
}

func soColetor(senha string) func(nethttp.Handler) nethttp.Handler {
	esperada := sha256.Sum256([]byte(senha))
	return func(proximo nethttp.Handler) nethttp.Handler {
		return nethttp.HandlerFunc(func(w nethttp.ResponseWriter, r *nethttp.Request) {
			usuario, informada, _ := r.BasicAuth()
			resumo := sha256.Sum256([]byte(informada))
			if usuario != usuarioColetor || subtle.ConstantTimeCompare(resumo[:], esperada[:]) != 1 {
				problema.Responder(w, r, problema.NaoAutenticado())
				return
			}
			proximo.ServeHTTP(w, r)
		})
	}
}

func receber(registro coleta.Registro) nethttp.HandlerFunc {
	return func(w nethttp.ResponseWriter, r *nethttp.Request) {
		var nova coleta.NovaColeta
		if err := problema.Ler(w, r, &nova); err != nil {
			problema.Responder(w, r, err)
			return
		}
		registrada, err := registro.Registrar(r.Context(), nova)
		if err != nil {
			problema.Responder(w, r, traduzir(err))
			return
		}
		problema.JSON(w, nethttp.StatusCreated, resposta{registrada.ID, registrada.RecebidaEm, nova.Avisos()})
	}
}

func traduzir(err error) error {
	var invalida coleta.Invalida
	if errors.As(err, &invalida) {
		campos := make([]problema.Campo, len(invalida.Campos))
		for i, c := range invalida.Campos {
			campos[i] = problema.Campo(c)
		}
		return problema.Invalido(campos...)
	}
	for _, conflito := range []error{coleta.ErrAmostraRepetida, coleta.ErrColetaRepetida, coleta.ErrContraprovaRepetida} {
		if errors.Is(err, conflito) {
			return problema.Conflito(conflito.Error())
		}
	}
	return err
}
