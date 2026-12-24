// Package dadospessoais protects the producers' CPF and bank account.
package dadospessoais

import (
	"crypto/aes"
	"crypto/cipher"
	"crypto/hmac"
	"crypto/rand"
	"crypto/sha256"
	"encoding/base64"
	"encoding/hex"
	"encoding/json"
	"errors"
	"regexp"
	"strconv"
	"strings"
)

var (
	banco        = regexp.MustCompile(`^\d{3}$`)
	agencia      = regexp.MustCompile(`^\d{1,5}(-[\dXx])?$`)
	numeroConta  = regexp.MustCompile(`^\d{1,13}(-[\dXx])?$`)
	formatoDoCPF = regexp.MustCompile(`^\d{11}$`)
)

// Conta is where the producer is paid.
type Conta struct {
	Banco   string `json:"banco"`
	Agencia string `json:"agencia"`
	Numero  string `json:"numero"`
}

// Valida checks the format of the account.
func (c Conta) Valida() bool {
	return banco.MatchString(c.Banco) && agencia.MatchString(c.Agencia) && numeroConta.MatchString(c.Numero)
}

// Cofre encrypts and hashes with keys kept outside the database.
type Cofre struct {
	cifra       cipher.AEAD
	chaveDoHash []byte
}

// NovoCofre derives one key for each use from the 32 bytes in base64.
func NovoCofre(chaveBase64 string) (*Cofre, error) {
	chave, err := base64.StdEncoding.DecodeString(chaveBase64)
	if err != nil || len(chave) != 32 {
		return nil, errors.New("CHAVE_CIFRA_CONTA deve ter 32 bytes em base64: gere com openssl rand -base64 32")
	}
	bloco, err := aes.NewCipher(resumir(chave, "conta-bancaria"))
	if err != nil {
		return nil, err
	}
	cifra, err := cipher.NewGCM(bloco)
	return &Cofre{cifra: cifra, chaveDoHash: resumir(chave, "cpf")}, err
}

func resumir(chave []byte, texto string) []byte {
	h := hmac.New(sha256.New, chave)
	h.Write([]byte(texto))
	return h.Sum(nil)
}

// CifrarConta ties the encrypted account to the producer: copied to another row, it no longer opens.
func (c *Cofre) CifrarConta(produtorID int, conta Conta) ([]byte, error) {
	texto, err := json.Marshal(conta)
	if err != nil {
		return nil, err
	}
	nonce := make([]byte, c.cifra.NonceSize())
	if _, err := rand.Read(nonce); err != nil {
		return nil, err
	}
	return c.cifra.Seal(nonce, nonce, texto, dono(produtorID)), nil
}

// DecifrarConta opens an encrypted account.
func (c *Cofre) DecifrarConta(produtorID int, cifrada []byte) (Conta, error) {
	tamanho := c.cifra.NonceSize()
	if len(cifrada) < tamanho {
		return Conta{}, errors.New("conta cifrada incompleta")
	}
	texto, err := c.cifra.Open(nil, cifrada[:tamanho], cifrada[tamanho:], dono(produtorID))
	if err != nil {
		return Conta{}, errors.New("conta cifrada com outra chave ou de outro produtor")
	}
	var conta Conta
	return conta, json.Unmarshal(texto, &conta)
}

func dono(produtorID int) []byte { return []byte("produtor:" + strconv.Itoa(produtorID)) }

// HashDoCPF allows searches without keeping the number. The key prevents testing every possible CPF.
func (c *Cofre) HashDoCPF(cpf string) string { return hex.EncodeToString(resumir(c.chaveDoHash, cpf)) }

// LerCPF removes the punctuation and checks the two check digits.
func LerCPF(texto string) (string, bool) {
	cpf := strings.NewReplacer(".", "", "-", "").Replace(texto)
	if !formatoDoCPF.MatchString(cpf) || strings.Count(cpf, cpf[:1]) == len(cpf) {
		return "", false
	}
	return cpf, digitoDoCPF(cpf[:9]) == cpf[9] && digitoDoCPF(cpf[:10]) == cpf[10]
}

func digitoDoCPF(digitos string) byte {
	soma := 0
	for i := range digitos {
		soma += int(digitos[i]-'0') * (len(digitos) + 1 - i)
	}
	return byte(soma*10%11%10) + '0'
}
