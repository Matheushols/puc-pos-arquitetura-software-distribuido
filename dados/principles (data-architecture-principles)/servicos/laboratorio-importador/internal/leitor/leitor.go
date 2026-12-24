// Package leitor reads the laboratory file as a stream, without loading it all in memory.
package leitor

import (
	"encoding/csv"
	"errors"
	"fmt"
	"io"

	"ordenha/laboratorio-importador/internal/contrato"
)

// Leitor goes through the analyses of a file. It has the shape of pgx.CopyFromSource.
type Leitor struct {
	csv   *csv.Reader
	atual contrato.Analise
	err   error
}

// Abrir checks the header against the contract.
func Abrir(origem io.Reader) (*Leitor, error) {
	leitor := csv.NewReader(origem)
	leitor.ReuseRecord = true
	cabecalho, err := leitor.Read()
	if errors.Is(err, io.EOF) {
		return nil, errors.New("arquivo vazio")
	}
	if err != nil {
		return nil, err
	}
	return &Leitor{csv: leitor}, contrato.ConferirCabecalho(cabecalho)
}

// Next advances to the next line. It stops at the end of the file or at the first error.
func (l *Leitor) Next() bool {
	campos, err := l.csv.Read()
	if errors.Is(err, io.EOF) {
		return false
	}
	if err != nil {
		l.err = err
		return false
	}
	if l.atual, err = contrato.Converter(campos); err != nil {
		linha, _ := l.csv.FieldPos(0)
		l.err = fmt.Errorf("linha %d: %w", linha, err)
		return false
	}
	return true
}

// Values returns the current line in the order of the contract.
func (l *Leitor) Values() ([]any, error) {
	a := l.atual
	return []any{a.CodigoBarras, a.AnalisadaEm, a.GorduraPct, a.ProteinaPct, a.CCSMil, a.CBTMil}, nil
}

// Err returns what stopped the reading, or nil at the end of the file.
func (l *Leitor) Err() error { return l.err }
