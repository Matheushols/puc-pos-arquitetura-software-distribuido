package main

import (
	"cmp"
	"errors"
	"fmt"
	"os"
	"path/filepath"

	"cuidar/plataforma/internal/armazenamento"
	"cuidar/plataforma/internal/dominio"
	"cuidar/plataforma/internal/politicas"
	"cuidar/plataforma/internal/publicacao"
	"cuidar/plataforma/internal/registro"
	"cuidar/plataforma/internal/relogio"
)

func pastaGovernanca() string {
	return cmp.Or(os.Getenv("MALHA_GOVERNANCA"), "/malha/governanca")
}

func pastaDominios() string {
	return cmp.Or(os.Getenv("MALHA_DOMINIOS"), "/malha/dominios")
}

// servicoLocal needs only the files: contract and policies.
func servicoLocal() (*publicacao.Servico, error) {
	dominios, err := dominio.Carregar(pastaGovernanca())
	if err != nil {
		return nil, err
	}
	pasta, err := os.Getwd()
	if err != nil {
		return nil, err
	}
	d, err := dominios.PorNome(filepath.Base(pasta))
	if err != nil {
		return nil, fmt.Errorf("rode na pasta de um domínio: %w", err)
	}
	agora, err := relogio.DoAmbiente()
	if err != nil {
		return nil, err
	}
	return &publicacao.Servico{Dominio: d, Dominios: dominios, Politicas: politicas.Em(pastaGovernanca()), Agora: agora,
		Origem: os.Getenv("ORIGENS_URL"), Segredo: os.Getenv("PSEUDONIMO_SEGREDO")}, nil
}

// servico also talks to the storage, with the credential of the domain.
func servico() (*publicacao.Servico, error) {
	s, err := servicoLocal()
	if err != nil {
		return nil, err
	}
	if s.S3, err = armazenamento.DoAmbiente(); err != nil {
		return nil, err
	}
	if s.Armazem, err = armazenamento.Novo(s.S3); err != nil {
		return nil, err
	}
	s.Registro = registro.Novo(s.Armazem, s.Dominios)
	return s, nil
}

func abrirProduto(s *publicacao.Servico, a argumentos) (*publicacao.Produto, error) {
	p, err := publicacao.Abrir(s.Dominio, a.posicionais[0], a.opcoes["contrato"])
	if errors.Is(err, os.ErrNotExist) {
		return nil, fmt.Errorf("produto não encontrado em %s: %w", s.Dominio.Nome, err)
	}
	return p, err
}
