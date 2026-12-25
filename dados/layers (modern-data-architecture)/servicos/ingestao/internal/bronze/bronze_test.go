package bronze

import "testing"

func TestInterpretar(t *testing.T) {
	casos := []struct {
		nome, payload string
		id            any
		documento     string
	}{
		{"evento", `{"evento_id":"e1","x":1}`, "e1", `{"evento_id":"e1","x":1}`},
		{"sem identificador", `{"x":1}`, nil, `{"x":1}`},
		{"identificador que não é texto", `{"evento_id":7}`, nil, `{"evento_id":7}`},
		{"JSON que não é objeto", `[1]`, nil, `[1]`},
		{"texto", "não é \"json\"", nil, `"não é \"json\""`},
		{"bytes", "\xff\x01", nil, `"�\u0001"`},
		{"vazio", "", nil, `""`},
	}
	for _, c := range casos {
		t.Run(c.nome, func(t *testing.T) {
			if id, documento := interpretar([]byte(c.payload)); id != c.id || documento != c.documento {
				t.Fatalf("interpretar = %v, %s", id, documento)
			}
		})
	}
}
