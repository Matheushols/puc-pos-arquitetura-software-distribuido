package dadospessoais

import (
	"bytes"
	"testing"
)

const chave = "AAECAwQFBgcICQoLDA0ODxAREhMUFRYXGBkaGxwdHh8="

func TestContaCifrada(t *testing.T) {
	cofre, err := NovoCofre(chave)
	if err != nil {
		t.Fatal(err)
	}
	conta := Conta{"001", "1234-5", "98765-X"}
	cifrada, err := cofre.CifrarConta(1042, conta)
	if err != nil || bytes.Contains(cifrada, []byte("98765")) {
		t.Fatalf("não cifrou: %v", err)
	}
	if aberta, err := cofre.DecifrarConta(1042, cifrada); err != nil || aberta != conta {
		t.Errorf("abriu %+v, %v", aberta, err)
	}
	if _, err := cofre.DecifrarConta(1043, cifrada); err == nil {
		t.Error("a conta de um produtor abriu como se fosse de outro")
	}
	cifrada[len(cifrada)-1] ^= 1
	if _, err := cofre.DecifrarConta(1042, cifrada); err == nil {
		t.Error("abriu uma conta adulterada")
	}
}

func TestChaveInvalida(t *testing.T) {
	for _, ruim := range []string{"", "gere-com-openssl-rand-base64-32", "AAEC"} {
		if _, err := NovoCofre(ruim); err == nil {
			t.Errorf("aceitou a chave %q", ruim)
		}
	}
}

func TestCPF(t *testing.T) {
	if cpf, valido := LerCPF("529.982.247-25"); !valido || cpf != "52998224725" {
		t.Errorf("recusou um CPF válido: %q", cpf)
	}
	for _, ruim := range []string{"529.982.247-24", "111.111.111-11", "5299822472", ""} {
		if _, valido := LerCPF(ruim); valido {
			t.Errorf("aceitou %q", ruim)
		}
	}
}

func TestFormatoDaConta(t *testing.T) {
	for _, ruim := range []Conta{{"1", "1234", "1"}, {"001", "=1+1", "1"}, {"001", "1234", ""}} {
		if ruim.Valida() {
			t.Errorf("aceitou %+v", ruim)
		}
	}
}
