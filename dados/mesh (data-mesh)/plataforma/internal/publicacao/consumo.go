package publicacao

import (
	"context"
	"errors"
	"fmt"
	"os"
	"path/filepath"
	"regexp"
	"slices"
	"strings"
	"time"

	"cuidar/plataforma/internal/analitico"
	"cuidar/plataforma/internal/armazenamento"
	"cuidar/plataforma/internal/registro"
)

// usoAvulso is a consumer without a product or report: queries of an analyst.
const usoAvulso = "consultas"

var usoValido = regexp.MustCompile(`^[a-z][a-z0-9-]*(\.[a-z][a-z0-9-]*)?$`)

// PedidoConsumo is what a domain says when it registers as a consumer.
type PedidoConsumo struct {
	Produto, Uso, Proposito string
	Campos                  []string // empty means all
	Maior                   int      // zero means the current one
}

// Consumir registers the domain as a consumer. Without a use, it registers every product in the folder that reads the data.
func (s *Servico) Consumir(ctx context.Context, pedido PedidoConsumo, pastaDoDominio string) ([]registro.Consumo, error) {
	malha, err := s.Registro.Carregar(ctx)
	if err != nil {
		return nil, err
	}
	if dono, err := s.Dominios.DoProduto(pedido.Produto); err != nil {
		return nil, err
	} else if dono.Nome == s.Dominio.Nome {
		return nil, errors.New("o domínio já lê os próprios produtos")
	}
	maiores := malha.Maiores(pedido.Produto)
	if len(maiores) == 0 {
		return nil, fmt.Errorf("%s ainda não foi publicado", pedido.Produto)
	}
	if pedido.Maior == 0 {
		pedido.Maior = maiores[len(maiores)-1]
	}
	if !slices.Contains(maiores, pedido.Maior) {
		return nil, fmt.Errorf("%s não tem a versão v%d", pedido.Produto, pedido.Maior)
	}
	if pedido.Campos, err = conferirCampos(malha, pedido); err != nil {
		return nil, err
	}
	usos, err := s.usos(pedido, pastaDoDominio)
	if err != nil {
		return nil, err
	}
	var consumos []registro.Consumo
	for _, uso := range usos {
		agora := s.Agora()
		c := registro.Consumo{Produto: pedido.Produto, Dominio: s.Dominio.Nome, Uso: uso, Proposito: pedido.Proposito,
			Campos: pedido.Campos, Maior: pedido.Maior, RegistradoEm: agora.Em, Ordem: agora.Ordem}
		if err := s.Registro.GravarConsumo(ctx, s.Dominio.Bucket, c); err != nil {
			return nil, err
		}
		consumos = append(consumos, c)
	}
	return consumos, nil
}

func conferirCampos(malha *registro.Malha, pedido PedidoConsumo) ([]string, error) {
	versao, _ := malha.Ultima(pedido.Produto, pedido.Maior)
	contrato, err := versao.LerContrato()
	if err != nil {
		return nil, err
	}
	existentes := contrato.NomesDosCampos()
	if len(pedido.Campos) == 0 {
		return existentes, nil
	}
	for _, campo := range pedido.Campos {
		if !slices.Contains(existentes, campo) {
			return nil, fmt.Errorf("%s v%d não tem o campo '%s'. Campos: %s", pedido.Produto, pedido.Maior, campo, strings.Join(existentes, ", "))
		}
	}
	return pedido.Campos, nil
}

func (s *Servico) usos(pedido PedidoConsumo, pasta string) (usos []string, err error) {
	if pedido.Uso != "" {
		if !usoValido.MatchString(pedido.Uso) {
			return nil, fmt.Errorf("uso inválido: '%s'", pedido.Uso)
		}
		if !strings.Contains(pedido.Uso, ".") {
			pedido.Uso = s.Dominio.Bucket + "." + pedido.Uso
		}
		return []string{pedido.Uso}, nil
	}
	arquivos, err := filepath.Glob(filepath.Join(pasta, "*", ArquivoTransformacao))
	if err != nil {
		return nil, err
	}
	for _, arquivo := range arquivos {
		conteudo, err := os.ReadFile(arquivo)
		if err != nil {
			return nil, err
		}
		if slices.Contains(analitico.ProdutosLidos(string(conteudo)), pedido.Produto) {
			usos = append(usos, s.Dominio.Bucket+"."+filepath.Base(filepath.Dir(arquivo)))
		}
	}
	if len(usos) == 0 {
		usos = []string{s.Dominio.Bucket + "." + usoAvulso}
	}
	return usos, nil
}

// EsperarAcesso waits until the storage applies the new permission.
func (s *Servico) EsperarAcesso(ctx context.Context, c registro.Consumo, limite time.Duration) error {
	ctx, cancelar := context.WithTimeout(ctx, limite)
	defer cancelar()
	bucket, nome, _ := strings.Cut(c.Produto, ".")
	for {
		_, err := s.Armazem.Listar(ctx, bucket, fmt.Sprintf("%s/v%d/", nome, c.Maior))
		if err == nil {
			return nil
		}
		if !errors.Is(err, armazenamento.ErrNegado) {
			return err
		}
		select {
		case <-ctx.Done():
			return fmt.Errorf("o consumo foi registrado, mas o armazenamento ainda não liberou a leitura: %w", err)
		case <-time.After(300 * time.Millisecond):
		}
	}
}

// Retirar ends a major version: only after 60 days beside the next one, and without consumers (RN09).
func (s *Servico) Retirar(ctx context.Context, id string, maior int) error {
	malha, err := s.Registro.Carregar(ctx)
	if err != nil {
		return err
	}
	if !slices.Contains(malha.Maiores(id), maior) {
		return fmt.Errorf("%s não tem a versão v%d em uso", id, maior)
	}
	recusa := &Recusa{Motivo: "pela RN09"}
	agora := s.Agora()
	fim, substituida := malha.FimDaConvivencia(id, maior)
	switch {
	case !substituida:
		recusa.Detalhes = append(recusa.Detalhes, fmt.Sprintf("não há uma versão maior que substitua a v%d", maior))
	case agora.Em.Before(fim):
		recusa.Detalhes = append(recusa.Detalhes, "a convivência de 60 dias vai até "+fim.In(agora.Em.Location()).Format("02/01/2006"))
	}
	for _, c := range malha.Consumidores(id) {
		if c.Maior == maior {
			recusa.Detalhes = append(recusa.Detalhes, "ainda é usada por "+c.Uso)
		}
	}
	if len(recusa.Detalhes) > 0 {
		return recusa
	}
	// The record comes first: nobody may start reading files that are being deleted.
	if err := s.Registro.GravarRetirada(ctx, registro.Retirada{Produto: id, Maior: maior, RetiradaEm: agora.Em}); err != nil {
		return err
	}
	chaves, err := s.Armazem.Listar(ctx, s.Dominio.Bucket, fmt.Sprintf("%s/v%d/", strings.TrimPrefix(id, s.Dominio.Bucket+"."), maior))
	if err != nil {
		return err
	}
	for _, chave := range chaves {
		if err := s.Armazem.Remover(ctx, s.Dominio.Bucket, chave); err != nil {
			return err
		}
	}
	return nil
}
