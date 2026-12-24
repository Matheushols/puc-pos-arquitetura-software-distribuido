// Package permissoes turns the registered consumers into the identities of the storage: the permission follows the contract.
package permissoes

import (
	"encoding/json"
	"errors"
	"fmt"
	"os"
	"path/filepath"
	"strings"

	"cuidar/plataforma/internal/dominio"
	"cuidar/plataforma/internal/registro"
)

const plataforma = "plataforma"

type credencial struct {
	Chave   string `json:"accessKey"`
	Segredo string `json:"secretKey"`
}

type identidade struct {
	Nome        string       `json:"name"`
	Credenciais []credencial `json:"credentials"`
	Acoes       []string     `json:"actions"`
}

type arquivo struct {
	Identidades []identidade `json:"identities"`
}

// Gerar writes the identities: the platform manages the buckets, and each domain writes to its own bucket, reads the
// registry and reads only the versions that it registered as a consumer. variavel reads the credentials (os.Getenv).
func Gerar(dominios dominio.Dominios, malha *registro.Malha, variavel func(string) string) ([]byte, error) {
	admin, err := identificar(plataforma, variavel)
	if err != nil {
		return nil, err
	}
	admin.Acoes = []string{"Admin"}
	identidades := []identidade{admin}
	chaves := map[string]bool{admin.Credenciais[0].Chave: true}
	for _, d := range dominios {
		i, err := identificar(d.Bucket, variavel)
		if err != nil {
			return nil, err
		}
		if chave := i.Credenciais[0].Chave; chaves[chave] {
			return nil, fmt.Errorf("a chave '%s' é de dois domínios", chave)
		} else {
			chaves[chave] = true
		}
		i.Acoes = acoes(d, dominios, malha)
		identidades = append(identidades, i)
	}
	return json.MarshalIndent(arquivo{identidades}, "", "  ")
}

// Iniciais lets the storage start before the registry can be read. "docker compose run" repeats this step every time, so it
// keeps the permissions of the current file: only the running platform, which reads the registry, may change them.
func Iniciais(dominios dominio.Dominios, atual []byte, variavel func(string) string) ([]byte, error) {
	conteudo, err := Gerar(dominios, &registro.Malha{}, variavel)
	if err != nil || len(atual) == 0 {
		return conteudo, err
	}
	var antes, depois arquivo
	if err := errors.Join(json.Unmarshal(atual, &antes), json.Unmarshal(conteudo, &depois)); err != nil {
		return nil, err
	}
	for i, nova := range depois.Identidades {
		for _, antiga := range antes.Identidades {
			if antiga.Nome == nova.Nome {
				depois.Identidades[i].Acoes = antiga.Acoes
			}
		}
	}
	return json.MarshalIndent(depois, "", "  ")
}

func identificar(nome string, variavel func(string) string) (identidade, error) {
	prefixo := strings.ToUpper(strings.ReplaceAll(nome, "-", "_")) + "_S3_"
	c := credencial{variavel(prefixo + "CHAVE"), variavel(prefixo + "SEGREDO")}
	if c.Chave == "" || c.Segredo == "" {
		return identidade{}, errors.New("faltam " + prefixo + "CHAVE e " + prefixo + "SEGREDO")
	}
	return identidade{Nome: nome, Credenciais: []credencial{c}}, nil
}

func acoes(d dominio.Dominio, dominios dominio.Dominios, malha *registro.Malha) []string {
	lista := []string{"Read:" + d.Bucket, "Write:" + d.Bucket, "List:" + d.Bucket}
	ler := func(caminho string) { lista = append(lista, "Read:"+caminho+"*", "List:"+caminho+"*") }
	for _, outro := range dominios {
		if outro.Bucket != d.Bucket {
			ler(outro.Bucket + "/" + registro.Prefixo)
		}
	}
	for _, c := range malha.Consumos() {
		dono, err := dominios.DoProduto(c.Produto)
		// The registry is written by the consumers: only what the owner really published gives access.
		if _, publicada := malha.Ultima(c.Produto, c.Maior); c.Dominio != d.Nome || err != nil || !publicada {
			continue
		}
		produto := strings.TrimPrefix(c.Produto, dono.Bucket+".")
		ler(fmt.Sprintf("%s/%s/v%d/", dono.Bucket, produto, c.Maior))
	}
	return lista
}

// Gravar replaces the file at once, so that the storage never reads half of it.
func Gravar(destino string, conteudo []byte) error {
	novo, err := os.CreateTemp(filepath.Dir(destino), ".identidades-*")
	if err != nil {
		return err
	}
	_, err = novo.Write(conteudo)
	if err = errors.Join(err, novo.Close()); err != nil {
		return errors.Join(err, os.Remove(novo.Name()))
	}
	return os.Rename(novo.Name(), destino)
}
