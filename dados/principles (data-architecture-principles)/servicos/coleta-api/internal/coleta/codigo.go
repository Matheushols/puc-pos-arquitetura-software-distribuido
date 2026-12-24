package coleta

import (
	"regexp"
)

var formatoDoCodigo = regexp.MustCompile(`^[A-Z]-[0-9]{4,10}$`)

// Weights of the digits from right to left, all different, so that swapping two digits changes the check digit.
var pesos = [...]int{4, 9, 3, 8, 2, 7, 1, 6, 5}

// codigoBarrasValido checks a label such as A-0319: a letter and digits, of which the last is the check digit (modulo 11).
// Numbers whose remainder is 10 are never printed on labels.
func codigoBarrasValido(codigo string) bool {
	if !formatoDoCodigo.MatchString(codigo) {
		return false
	}
	digitos := codigo[2:]
	ultimo := len(digitos) - 1
	soma := 0
	for i := ultimo - 1; i >= 0; i-- {
		soma += int(digitos[i]-'0') * pesos[ultimo-1-i]
	}
	return soma%11 == int(digitos[ultimo]-'0')
}
