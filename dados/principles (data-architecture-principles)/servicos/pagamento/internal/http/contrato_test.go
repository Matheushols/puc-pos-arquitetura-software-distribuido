package http

import (
	"testing"

	"ordenha/comum/documentacao/conferencia"
)

func TestContratoIgualAsRotas(t *testing.T) { conferencia.Conferir(t, API{}.Rotas(), Contrato) }
