package http

import (
	"testing"

	"ordenha/coleta-api/internal/coleta"
	"ordenha/comum/documentacao/conferencia"
)

func TestContratoIgualAsRotas(t *testing.T) {
	conferencia.Conferir(t, Rotas(coleta.Registro{}, "senha"), Contrato)
}
