// Package dependencias checks the dependency rules of section 17 with "go list -deps".
package dependencias

import (
	"os/exec"
	"strings"
	"testing"
)

// Proibidas are the packages that a domain cannot reach, not even through another package.
var Proibidas = []string{"net/http", "github.com/jackc/pgx", "/internal/http", "/internal/armazenamento"}

// Verificar fails when a domain package depends on HTTP or on the database.
func Verificar(t *testing.T, dominios ...string) {
	t.Helper()
	for _, dominio := range dominios {
		saida, err := exec.Command("go", "list", "-deps", dominio).Output()
		if err != nil {
			t.Fatalf("go list %s: %v", dominio, err)
		}
		for _, pacote := range strings.Fields(string(saida)) {
			for _, proibida := range Proibidas {
				if strings.Contains(pacote, proibida) {
					t.Errorf("%s depende de %s", dominio, pacote)
				}
			}
		}
	}
}
