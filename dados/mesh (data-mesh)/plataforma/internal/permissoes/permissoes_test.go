package permissoes

import (
	"strings"
	"testing"

	"cuidar/plataforma/internal/dominio"
	"cuidar/plataforma/internal/registro"
)

var dominios = dominio.Dominios{{Nome: "contas-medicas", Bucket: "contas", Dono: "a"}, {Nome: "atuaria", Bucket: "atuaria", Dono: "b"}}

func TestCadaDominioEscreveSoNoSeuBucket(t *testing.T) {
	conteudo, err := Gerar(dominios, &registro.Malha{}, func(nome string) string { return nome })
	if err != nil {
		t.Fatal(err)
	}
	if s := string(conteudo); strings.Count(s, "Write:") != 2 || !strings.Contains(s, "Read:contas/_registro/*") || strings.Contains(s, "Read:contas/*") {
		t.Fatal(s)
	}
}

// "docker compose run" repeats the initial step: it must not take away what the consumers have.
func TestIniciaisMantemPermissoes(t *testing.T) {
	antes, err := Gerar(dominios, &registro.Malha{}, func(nome string) string { return nome })
	if err != nil {
		t.Fatal(err)
	}
	comConsumo := strings.Replace(string(antes), `"List:atuaria"`, `"List:atuaria", "Read:contas/despesa/v1/*"`, 1)
	depois, err := Iniciais(dominios, []byte(comConsumo), func(nome string) string { return "nova-" + nome })
	if err != nil {
		t.Fatal(err)
	}
	if s := string(depois); !strings.Contains(s, "Read:contas/despesa/v1/*") || strings.Contains(s, `"ATUARIA_S3_SEGREDO"`) {
		t.Fatalf("devia manter a permissão e trocar a senha: %s", s)
	}
}

func TestCredenciaisRepetidasOuVazias(t *testing.T) {
	for _, chave := range []string{"igual", ""} {
		if _, err := Gerar(dominios, &registro.Malha{}, func(string) string { return chave }); err == nil {
			t.Errorf("aceitou a chave %q para todos os domínios", chave)
		}
	}
}
