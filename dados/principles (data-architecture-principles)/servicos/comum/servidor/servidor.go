// Package servidor runs an HTTP service with health check and orderly shutdown.
package servidor

import (
	"context"
	"errors"
	"fmt"
	"log/slog"
	"net/http"
	"os"
	"os/signal"
	"syscall"
	"time"
)

func porta() string {
	if p := os.Getenv("PORTA"); p != "" {
		return p
	}
	return "8080"
}

// Contexto is cancelled when the container is asked to stop.
func Contexto() (context.Context, context.CancelFunc) {
	return signal.NotifyContext(context.Background(), os.Interrupt, syscall.SIGTERM)
}

// Servir answers requests until the context is cancelled, then waits for the ones in progress.
func Servir(ctx context.Context, rotas http.Handler) error {
	s := &http.Server{
		Addr:              ":" + porta(),
		Handler:           rotas,
		ReadHeaderTimeout: 5 * time.Second,
		ReadTimeout:       15 * time.Second,
		WriteTimeout:      2 * time.Minute,
		IdleTimeout:       time.Minute,
	}
	falha := make(chan error, 1)
	go func() { falha <- s.ListenAndServe() }()
	slog.Info("servindo", "porta", porta())
	select {
	case err := <-falha:
		return err
	case <-ctx.Done():
	}
	limite, cancelar := context.WithTimeout(context.Background(), 20*time.Second)
	defer cancelar()
	if err := s.Shutdown(limite); err != nil && !errors.Is(err, http.ErrServerClosed) {
		return err
	}
	return nil
}

// Verificar is the "saude" subcommand: the final image has no shell, wget or curl.
func Verificar() error {
	cliente := http.Client{Timeout: 2 * time.Second}
	resposta, err := cliente.Get("http://localhost:" + porta() + "/saude")
	if err != nil {
		return err
	}
	defer resposta.Body.Close()
	if resposta.StatusCode != http.StatusOK {
		return fmt.Errorf("saude respondeu %d", resposta.StatusCode)
	}
	return nil
}
