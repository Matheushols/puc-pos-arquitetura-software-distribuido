package coleta

import (
	"context"
	"errors"
	"testing"
	"time"

	"github.com/shopspring/decimal"

	"ordenha/comum/dependencias"
)

var agora = time.Date(2027, 4, 12, 11, 0, 0, 0, time.UTC)

func valida(ajustes ...func(*NovaColeta)) NovaColeta {
	temperatura := decimal.RequireFromString("4.1")
	c := NovaColeta{FazendaID: 1042, TanqueID: 1, Instante: agora.Add(-time.Hour), VolumeLitros: decimal.NewFromInt(420),
		TemperaturaC: &temperatura, CodigoAmostra: "A-0305"}
	for _, ajustar := range ajustes {
		ajustar(&c)
	}
	return c
}

func comTemperatura(valor string) func(*NovaColeta) {
	return func(c *NovaColeta) { t := decimal.RequireFromString(valor); c.TemperaturaC = &t }
}

func comVolume(valor string) func(*NovaColeta) {
	return func(c *NovaColeta) { c.VolumeLitros = decimal.RequireFromString(valor) }
}

func TestValidar(t *testing.T) {
	casos := map[string]struct {
		coleta NovaColeta
		campo  string
	}{
		"válida":                              {valida(), ""},
		"T01 volume zero":                     {valida(comVolume("0")), "volumeLitros"},
		"volume negativo":                     {valida(comVolume("-1")), "volumeLitros"},
		"volume com 3 casas":                  {valida(comVolume("420.123")), "volumeLitros"},
		"volume absurdo":                      {valida(comVolume("100001")), "volumeLitros"},
		"T02 tanque a 9 °C é aceito":          {valida(comTemperatura("9.0")), ""},
		"7,04 °C não pode virar 7,0":          {valida(comTemperatura("7.04")), "temperaturaC"},
		"sem temperatura":                     {valida(func(c *NovaColeta) { c.TemperaturaC = nil }), "temperaturaC"},
		"sem instante":                        {valida(func(c *NovaColeta) { c.Instante = time.Time{} }), "instante"},
		"no futuro":                           {valida(func(c *NovaColeta) { c.Instante = agora.Add(6 * time.Minute) }), "instante"},
		"relógio do caminhão pouco adiantado": {valida(func(c *NovaColeta) { c.Instante = agora.Add(4 * time.Minute) }), ""},
		"dígito verificador errado":           {valida(func(c *NovaColeta) { c.CodigoAmostra = "A-0306" }), "codigoAmostra"},
		"dia sem amostra":                     {valida(func(c *NovaColeta) { c.CodigoAmostra = "" }), ""},
		"contraprova sem amostra":             {valida(func(c *NovaColeta) { c.CodigoAmostra = ""; c.ContraprovaDe = "A-0319" }), "contraprovaDe"},
	}
	for nome, caso := range casos {
		t.Run(nome, func(t *testing.T) {
			erros := caso.coleta.Validar(agora)
			if caso.campo == "" && len(erros) > 0 {
				t.Fatalf("recusou: %v", erros)
			}
			if caso.campo != "" && (len(erros) != 1 || erros[0].Campo != caso.campo) {
				t.Fatalf("esperava erro em %s, veio %v", caso.campo, erros)
			}
		})
	}
}

func TestCodigoBarras(t *testing.T) {
	for _, codigo := range []string{"A-0305", "A-0319", "A-0322"} {
		if !codigoBarrasValido(codigo) {
			t.Errorf("recusou %s", codigo)
		}
	}
	// Typing errors: a wrong digit, two swapped digits, wrong shape.
	for _, codigo := range []string{"A-0315", "A-3019", "A-0391", "a-0305", "A0305", "A-305", ""} {
		if codigoBarrasValido(codigo) {
			t.Errorf("aceitou %q", codigo)
		}
	}
}

func TestAvisoDeContraprova(t *testing.T) {
	if avisos := valida(comTemperatura("7.0")).Avisos(); len(avisos) != 0 {
		t.Errorf("7,0 °C está no limite, e avisou: %v", avisos)
	}
	if avisos := valida(comTemperatura("7.1")).Avisos(); len(avisos) != 1 {
		t.Errorf("não avisou a 7,1 °C")
	}
}

type repositorioFalso struct {
	amostras map[string]Amostra
	gravadas int
}

func (r *repositorioFalso) FazendaDoTanque(_ context.Context, tanque int) (int, bool, error) {
	return 1042, tanque == 1, nil
}

func (r *repositorioFalso) Amostra(_ context.Context, codigo string) (Amostra, bool, error) {
	a, existe := r.amostras[codigo]
	return a, existe, nil
}

func (r *repositorioFalso) Gravar(context.Context, Registrada) error { r.gravadas++; return nil }

func TestRegistrarConfereAOrigem(t *testing.T) {
	original := func(tanque int, idade time.Duration) map[string]Amostra {
		return map[string]Amostra{"A-0319": {tanque, agora.Add(-idade)}}
	}
	contraprova := func(c *NovaColeta) { c.CodigoAmostra = "A-0322"; c.ContraprovaDe = "A-0319" }
	casos := map[string]struct {
		coleta   NovaColeta
		amostras map[string]Amostra
		campo    string
	}{
		"tanque desconhecido":              {valida(func(c *NovaColeta) { c.TanqueID = 9 }), nil, "tanqueId"},
		"tanque de outra fazenda":          {valida(func(c *NovaColeta) { c.FazendaID = 9 }), nil, "fazendaId"},
		"contraprova":                      {valida(contraprova), original(1, 72*time.Hour), ""},
		"contraprova de amostra ausente":   {valida(contraprova), nil, "contraprovaDe"},
		"contraprova de outro tanque":      {valida(contraprova), original(2, 72*time.Hour), "contraprovaDe"},
		"contraprova de amostra posterior": {valida(contraprova), original(1, time.Minute), "contraprovaDe"},
	}
	for nome, caso := range casos {
		t.Run(nome, func(t *testing.T) {
			repositorio := &repositorioFalso{amostras: caso.amostras}
			_, err := Registro{repositorio, func() time.Time { return agora }}.Registrar(context.Background(), caso.coleta)
			var invalida Invalida
			if caso.campo == "" {
				if err != nil || repositorio.gravadas != 1 {
					t.Fatalf("não gravou: %v", err)
				}
				return
			}
			if !errors.As(err, &invalida) || invalida.Campos[0].Campo != caso.campo || repositorio.gravadas != 0 {
				t.Fatalf("esperava erro em %s, veio %v", caso.campo, err)
			}
		})
	}
}

func TestDominioNaoConheceHTTPNemBanco(t *testing.T) {
	dependencias.Verificar(t, "ordenha/coleta-api/internal/coleta")
}
