// Package acesso knows who is calling and what each role can do.
package acesso

import (
	"context"
	"errors"
	"fmt"

	"golang.org/x/crypto/bcrypt"
)

// Papel is the role of a user.
type Papel string

// The roles of the payment service.
const (
	Financeiro Papel = "FINANCEIRO"
	Curador    Papel = "CURADOR"
	Produtor   Papel = "PRODUTOR"
)

// ErrCredenciais does not say whether the user exists.
var ErrCredenciais = errors.New("usuário ou senha inválidos")

// Usuario is an authenticated person. ProdutorID is zero for employees.
type Usuario struct {
	Login      string
	Papel      Papel
	ProdutorID int
}

// VePagamentosDe says whether the user can see and contest the payments of a producer.
func (u Usuario) VePagamentosDe(produtorID int) bool {
	return u.Papel == Financeiro || (u.Papel == Produtor && u.ProdutorID == produtorID)
}

// Repositorio keeps the users with the hash of their passwords.
type Repositorio interface {
	Usuario(ctx context.Context, login string) (usuario Usuario, senhaHash []byte, existe bool, err error)
	CriarAcesso(ctx context.Context, usuario Usuario, senhaHash []byte) (bool, error)
}

// Portaria checks credentials.
type Portaria struct {
	repositorio Repositorio
	hashInutil  []byte
}

// NovaPortaria prepares a hash that is compared when the user does not exist, so that both answers take the same time.
func NovaPortaria(repositorio Repositorio) (*Portaria, error) {
	hash, err := bcrypt.GenerateFromPassword([]byte("ninguém"), bcrypt.DefaultCost)
	return &Portaria{repositorio, hash}, err
}

// Autenticar returns the user, or ErrCredenciais.
func (p *Portaria) Autenticar(ctx context.Context, login, senha string) (Usuario, error) {
	usuario, hash, existe, err := p.repositorio.Usuario(ctx, login)
	if err != nil {
		return Usuario{}, err
	}
	if !existe {
		hash = p.hashInutil
	}
	if bcrypt.CompareHashAndPassword(hash, []byte(senha)) != nil || !existe {
		return Usuario{}, ErrCredenciais
	}
	return usuario, nil
}

// Criar adds a user. It reports false when the login already exists, and then nothing changes.
func (p *Portaria) Criar(ctx context.Context, usuario Usuario, senha string) (bool, error) {
	if len(senha) < 12 {
		return false, errors.New("a senha deve ter ao menos 12 caracteres")
	}
	if usuario.Papel != Financeiro && usuario.Papel != Curador && usuario.Papel != Produtor {
		return false, fmt.Errorf("papel %q desconhecido: use FINANCEIRO, CURADOR ou PRODUTOR", usuario.Papel)
	}
	if (usuario.Papel == Produtor) != (usuario.ProdutorID != 0) {
		return false, errors.New("o papel PRODUTOR, e só ele, pede o número do produtor")
	}
	hash, err := bcrypt.GenerateFromPassword([]byte(senha), bcrypt.DefaultCost)
	if err != nil {
		return false, err
	}
	return p.repositorio.CriarAcesso(ctx, usuario, hash)
}
