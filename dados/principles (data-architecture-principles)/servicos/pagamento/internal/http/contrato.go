package http

import _ "embed"

// Contrato is the OpenAPI description of the routes, checked against them in the tests.
//
//go:embed openapi.yaml
var Contrato []byte
