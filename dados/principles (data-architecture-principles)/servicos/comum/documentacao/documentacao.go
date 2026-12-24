// Package documentacao serves the OpenAPI contract of a service and the Swagger UI, which is embedded in the binary.
package documentacao

import (
	"net/http"

	"github.com/go-chi/chi/v5"
	"github.com/swaggest/swgui/v5emb"
)

const (
	pagina   = "/swagger-ui"
	contrato = "/openapi.yaml"
)

// Publicar adds the documentation routes. They need no credential: the contract has no data.
func Publicar(r chi.Router, titulo string, openapi []byte) {
	r.Get(contrato, func(w http.ResponseWriter, _ *http.Request) {
		w.Header().Set("Content-Type", "application/yaml; charset=utf-8")
		_, _ = w.Write(openapi)
	})
	r.Get(pagina, http.RedirectHandler(pagina+"/", http.StatusFound).ServeHTTP)
	r.Handle(pagina+"/*", v5emb.New(titulo, contrato, pagina+"/"))
}
