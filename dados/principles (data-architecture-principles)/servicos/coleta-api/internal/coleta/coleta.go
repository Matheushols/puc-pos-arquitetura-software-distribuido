// Package coleta holds the entry rules of the collections. It knows neither HTTP nor the database.
package coleta

import (
	"fmt"
	"time"

	"github.com/google/uuid"
	"github.com/shopspring/decimal"
)

var (
	// TemperaturaMaxima is the limit of RN01. Above it, the collection is kept and the sample is not valid for payment.
	TemperaturaMaxima = decimal.NewFromInt(7)

	volumeMaximo      = decimal.NewFromInt(100_000)
	temperaturaTeto   = decimal.NewFromInt(100)
	toleranciaRelogio = 5 * time.Minute
)

// ErroCampo is a malformed field.
type ErroCampo struct {
	Campo    string
	Mensagem string
}

// NovaColeta is what the electronic collector in the truck sends.
type NovaColeta struct {
	FazendaID    int              `json:"fazendaId"`
	TanqueID     int              `json:"tanqueId"`
	Instante     time.Time        `json:"instante"`
	VolumeLitros decimal.Decimal  `json:"volumeLitros"`
	TemperaturaC *decimal.Decimal `json:"temperaturaC"`
	Caminhao     string           `json:"caminhao"`
	// CodigoAmostra is empty on the days without a sample.
	CodigoAmostra string `json:"codigoAmostra"`
	// ContraprovaDe is the sample that this one replaces (RN05).
	ContraprovaDe string `json:"contraprovaDe"`
}

// Validar refuses only malformed data. A temperature above 7 °C is accepted: the dbt model marks the sample as
// invalid (RN01), and the fact stays recorded.
func (c NovaColeta) Validar(agora time.Time) []ErroCampo {
	var erros []ErroCampo
	recusar := func(campo, mensagem string) { erros = append(erros, ErroCampo{campo, mensagem}) }

	switch {
	case !c.VolumeLitros.IsPositive():
		recusar("volumeLitros", "deve ser maior que zero")
	case c.VolumeLitros.GreaterThan(volumeMaximo):
		recusar("volumeLitros", "acima da capacidade de um caminhão")
	case !temCasas(c.VolumeLitros, 2):
		recusar("volumeLitros", "deve ter no máximo 2 casas decimais")
	}
	switch {
	case c.TemperaturaC == nil:
		recusar("temperaturaC", "obrigatória")
	case c.TemperaturaC.Abs().GreaterThanOrEqual(temperaturaTeto):
		recusar("temperaturaC", "fora do que o sensor consegue medir")
	case !temCasas(*c.TemperaturaC, 1):
		// Rounding 7.04 to 7.0 in the database would turn an invalid sample into a valid one.
		recusar("temperaturaC", "deve ter no máximo 1 casa decimal")
	}
	if c.Instante.IsZero() {
		recusar("instante", "obrigatório")
	} else if c.Instante.After(agora.Add(toleranciaRelogio)) {
		recusar("instante", "no futuro")
	}
	if len(c.Caminhao) > 20 {
		recusar("caminhao", "deve ter no máximo 20 caracteres")
	}
	if c.CodigoAmostra != "" && !codigoBarrasValido(c.CodigoAmostra) {
		recusar("codigoAmostra", "formato ou dígito verificador inválido")
	}
	if c.ContraprovaDe != "" && c.CodigoAmostra == "" {
		recusar("contraprovaDe", "só pode ser informada junto com codigoAmostra")
	}
	return erros
}

func temCasas(valor decimal.Decimal, casas int32) bool { return valor.Equal(valor.Truncate(casas)) }

func (c NovaColeta) amostraInvalida() bool { return c.TemperaturaC.GreaterThan(TemperaturaMaxima) }

// Avisos tells the driver, at the farm, what the next collection needs (section 19.6).
func (c NovaColeta) Avisos() []string {
	if c.CodigoAmostra == "" || !c.amostraInvalida() {
		return []string{}
	}
	return []string{fmt.Sprintf("Tanque a %s °C, acima de %s °C: a amostra %s não vale para o pagamento. Colha a contraprova na próxima coleta.",
		c.TemperaturaC.StringFixed(1), TemperaturaMaxima, c.CodigoAmostra)}
}

// Registrada is a collection accepted by the platform.
type Registrada struct {
	ID         uuid.UUID
	Coleta     NovaColeta
	RecebidaEm time.Time
}
