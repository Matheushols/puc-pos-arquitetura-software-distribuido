// Package problema writes errors as Problem Details (RFC 9457).
package problema

import (
	"encoding/json"
	"errors"
	"io"
	"log/slog"
	"net/http"
)

const limiteDoCorpo = 64 << 10

// Campo is an error in one field of the request.
type Campo struct {
	Campo    string `json:"campo"`
	Mensagem string `json:"mensagem"`
}

// Erro is a business error that the caller can understand and fix.
type Erro struct {
	Status  int
	Titulo  string
	Detalhe string
	Campos  []Campo
}

func (e *Erro) Error() string { return e.Titulo + ": " + e.Detalhe }

// Invalido reports a request that breaks a rule of format or content.
func Invalido(campos ...Campo) *Erro {
	return &Erro{Status: http.StatusUnprocessableEntity, Titulo: "Dados inválidos",
		Detalhe: "Corrija os campos indicados.", Campos: campos}
}

// Conflito reports a request that the current state does not allow.
func Conflito(detalhe string) *Erro {
	return &Erro{Status: http.StatusConflict, Titulo: "Conflito", Detalhe: detalhe}
}

// NaoEncontrado reports something that does not exist.
func NaoEncontrado(detalhe string) *Erro {
	return &Erro{Status: http.StatusNotFound, Titulo: "Não encontrado", Detalhe: detalhe}
}

// Proibido reports something that the authenticated user cannot do.
func Proibido(detalhe string) *Erro {
	return &Erro{Status: http.StatusForbidden, Titulo: "Acesso negado", Detalhe: detalhe}
}

// NaoAutenticado reports missing or wrong credentials.
func NaoAutenticado() *Erro {
	return &Erro{Status: http.StatusUnauthorized, Titulo: "Não autenticado", Detalhe: "Informe usuário e senha."}
}

type corpo struct {
	Tipo    string  `json:"type"`
	Titulo  string  `json:"title"`
	Status  int     `json:"status"`
	Detalhe string  `json:"detail"`
	Caminho string  `json:"instance"`
	Campos  []Campo `json:"erros,omitempty"`
}

// Responder writes the error. Anything that is not an Erro is logged and hidden from the caller.
func Responder(w http.ResponseWriter, r *http.Request, err error) {
	var e *Erro
	if !errors.As(err, &e) {
		slog.ErrorContext(r.Context(), "falha inesperada", "caminho", r.URL.Path, "erro", err)
		e = &Erro{Status: http.StatusInternalServerError, Titulo: "Erro interno", Detalhe: "Tente de novo mais tarde."}
	}
	if e.Status == http.StatusUnauthorized {
		w.Header().Set("WWW-Authenticate", `Basic realm="ordenha", charset="UTF-8"`)
	}
	w.Header().Set("Content-Type", "application/problem+json")
	w.WriteHeader(e.Status)
	_ = json.NewEncoder(w).Encode(corpo{"about:blank", e.Titulo, e.Status, e.Detalhe, r.URL.Path, e.Campos})
}

// JSON writes a successful response.
func JSON(w http.ResponseWriter, status int, valor any) {
	w.Header().Set("Content-Type", "application/json")
	w.Header().Set("Cache-Control", "no-store")
	w.WriteHeader(status)
	_ = json.NewEncoder(w).Encode(valor)
}

// Ler decodes the request body, refusing unknown fields and large bodies.
func Ler(w http.ResponseWriter, r *http.Request, destino any) error {
	leitor := json.NewDecoder(http.MaxBytesReader(w, r.Body, limiteDoCorpo))
	leitor.DisallowUnknownFields()
	if err := leitor.Decode(destino); err != nil {
		return &Erro{Status: http.StatusBadRequest, Titulo: "Corpo inválido", Detalhe: err.Error()}
	}
	if _, err := leitor.Token(); !errors.Is(err, io.EOF) {
		return &Erro{Status: http.StatusBadRequest, Titulo: "Corpo inválido", Detalhe: "há conteúdo depois do JSON"}
	}
	return nil
}
