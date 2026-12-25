// Package saude has the health command used by Docker Compose: the images have no shell and no curl.
package saude

import (
	"fmt"
	"net/http"
	"time"
)

// Verificar asks the service in this same container if it is healthy.
func Verificar(endereco string) error {
	cliente := http.Client{Timeout: 2 * time.Second}
	resposta, err := cliente.Get("http://127.0.0.1" + endereco + "/saude")
	if err != nil {
		return err
	}
	defer func() { _ = resposta.Body.Close() }()
	if resposta.StatusCode >= http.StatusBadRequest {
		return fmt.Errorf("resposta %d", resposta.StatusCode)
	}
	return nil
}
