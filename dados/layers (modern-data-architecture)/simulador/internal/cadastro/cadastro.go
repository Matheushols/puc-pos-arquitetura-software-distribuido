// Package cadastro reads the stations and bicycles, from the same files that dbt loads.
package cadastro

import (
	"encoding/csv"
	"fmt"
	"os"
	"path/filepath"
	"strconv"
)

// Estacao is a station of the city.
type Estacao struct {
	Slug                string
	Latitude, Longitude float64
	Docas               int
}

// Bicicleta is a bicycle. EnviaTemperatura is only true for the electric ones of the new lot.
type Bicicleta struct {
	ID                         string
	Eletrica, EnviaTemperatura bool
}

const firmwareComTemperatura = 3

// Cadastro has everything that publishes events.
type Cadastro struct {
	Estacoes   []Estacao
	Bicicletas []Bicicleta
}

// Ler reads the two files of the folder.
func Ler(pasta string) (Cadastro, error) {
	estacoes, err := ler(filepath.Join(pasta, "estacoes.csv"), func(campos map[string]string) (e Estacao, err error) {
		e.Slug = campos["slug"]
		if e.Latitude, err = strconv.ParseFloat(campos["latitude"], 64); err != nil {
			return e, err
		}
		if e.Longitude, err = strconv.ParseFloat(campos["longitude"], 64); err != nil {
			return e, err
		}
		e.Docas, err = strconv.Atoi(campos["docas"])
		return e, err
	})
	if err != nil {
		return Cadastro{}, err
	}
	bicicletas, err := ler(filepath.Join(pasta, "bicicletas.csv"), func(campos map[string]string) (Bicicleta, error) {
		firmware, err := strconv.Atoi(campos["versao_firmware"])
		return Bicicleta{campos["bicicleta_id"], campos["eletrica"] == "true", firmware >= firmwareComTemperatura}, err
	})
	return Cadastro{estacoes, bicicletas}, err
}

func ler[T any](caminho string, converter func(map[string]string) (T, error)) ([]T, error) {
	arquivo, err := os.Open(caminho)
	if err != nil {
		return nil, err
	}
	defer func() { _ = arquivo.Close() }()
	linhas, err := csv.NewReader(arquivo).ReadAll()
	if err != nil || len(linhas) == 0 {
		return nil, fmt.Errorf("%s vazio ou inválido: %w", caminho, err)
	}
	var itens []T
	for _, linha := range linhas[1:] {
		campos := make(map[string]string, len(linha))
		for i, valor := range linha {
			campos[linhas[0][i]] = valor
		}
		item, err := converter(campos)
		if err != nil {
			return nil, fmt.Errorf("%s: %w", caminho, err)
		}
		itens = append(itens, item)
	}
	return itens, nil
}

// Estacao finds a station by its name in the topic.
func (c Cadastro) Estacao(slug string) (Estacao, error) {
	for _, e := range c.Estacoes {
		if e.Slug == slug {
			return e, nil
		}
	}
	return Estacao{}, fmt.Errorf("estação %q não existe", slug)
}
