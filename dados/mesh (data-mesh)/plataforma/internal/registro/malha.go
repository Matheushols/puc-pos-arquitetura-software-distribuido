package registro

import (
	"slices"
	"time"
)

// Convivencia is how long a major version lives beside the next one (RN09).
const Convivencia = 60 * 24 * time.Hour

// Malha is a snapshot of the registry.
type Malha struct {
	versoes     []Versao
	publicacoes []Publicacao
	consumos    []Consumo
	retiradas   []Retirada
}

// Produtos lists the published products.
func (m *Malha) Produtos() (ids []string) {
	for _, v := range m.versoes {
		ids = append(ids, v.Produto)
	}
	slices.Sort(ids)
	return slices.Compact(ids)
}

// Maiores lists the major versions in use of a product, in order. Only versions with data count.
func (m *Malha) Maiores(produto string) (maiores []int) {
	for _, p := range m.publicacoes {
		if p.Produto == produto && !m.Retirada(produto, p.Maior) {
			maiores = append(maiores, p.Maior)
		}
	}
	slices.Sort(maiores)
	return slices.Compact(maiores)
}

// Retirada tells whether a major version has ended.
func (m *Malha) Retirada(produto string, maior int) bool {
	return slices.ContainsFunc(m.retiradas, func(r Retirada) bool { return r.Produto == produto && r.Maior == maior })
}

// Ultima is the last contract of a major version.
func (m *Malha) Ultima(produto string, maior int) (Versao, bool) {
	for _, v := range slices.Backward(m.versoes) {
		if v.Produto == produto && v.numero().Maior == maior {
			return v, true
		}
	}
	return Versao{}, false
}

// Base is the contract that a new one is compared with: the last of the same major version, or of the previous one.
func (m *Malha) Base(produto string, maior int) (base Versao, existe bool) {
	for _, v := range m.versoes {
		n := v.numero().Maior
		if v.Produto != produto || n > maior || (existe && n < base.numero().Maior) {
			continue
		}
		base, existe = v, true
	}
	return base, existe
}

// UltimaPublicacao is the last delivery of a major version.
func (m *Malha) UltimaPublicacao(produto string, maior int) (Publicacao, bool) {
	for _, p := range slices.Backward(m.publicacoes) {
		if p.Produto == produto && p.Maior == maior {
			return p, true
		}
	}
	return Publicacao{}, false
}

// Consumidores lists who reads a product.
func (m *Malha) Consumidores(produto string) (consumos []Consumo) {
	for _, c := range m.consumos {
		if c.Produto == produto {
			consumos = append(consumos, c)
		}
	}
	return consumos
}

// Consumos lists every consumer of the mesh.
func (m *Malha) Consumos() []Consumo { return m.consumos }

// ConsumoDe finds the record that lets a domain read a product. The record of the given use comes first.
func (m *Malha) ConsumoDe(dominio, produto, uso string) (escolhido Consumo, existe bool) {
	for _, c := range m.consumos {
		if c.Dominio != dominio || c.Produto != produto {
			continue
		}
		if c.Uso == uso {
			return c, true
		}
		if !existe {
			escolhido, existe = c, true
		}
	}
	return escolhido, existe
}

// Aviso tells a consumer about a new version of a product (RN10).
type Aviso struct {
	Consumo Consumo
	Versao  Versao
	// Prazo is when the version in use may be retired. Zero when it stays.
	Prazo time.Time
}

// Avisos lists the versions published after each consumer of the domain registered.
func (m *Malha) Avisos(dominio string) (avisos []Aviso) {
	for _, c := range m.consumos {
		if c.Dominio != dominio {
			continue
		}
		for _, v := range m.versoes {
			if v.Produto != c.Produto || v.Ordem <= c.Ordem {
				continue
			}
			aviso := Aviso{Consumo: c, Versao: v}
			if v.numero().Maior > c.Maior {
				aviso.Prazo, _ = m.FimDaConvivencia(c.Produto, c.Maior)
			}
			avisos = append(avisos, aviso)
		}
	}
	return avisos
}

// FimDaConvivencia is when a major version may be retired: 60 days after the first contract of a later one.
func (m *Malha) FimDaConvivencia(produto string, maior int) (time.Time, bool) {
	for _, v := range m.versoes {
		if v.Produto == produto && v.numero().Maior > maior {
			return v.AprovadaEm.Add(Convivencia), true
		}
	}
	return time.Time{}, false
}
