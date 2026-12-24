// Package armazenamento talks to the S3 storage with the credential of one domain.
package armazenamento

import (
	"bytes"
	"context"
	"errors"
	"fmt"
	"io"
	"net/url"
	"os"

	"github.com/minio/minio-go/v7"
	"github.com/minio/minio-go/v7/pkg/credentials"
)

// ErrNegado means that the identity of the domain has no permission.
var ErrNegado = errors.New("acesso negado pelo armazenamento")

// Configuracao is the address of the storage and the credential of the domain.
type Configuracao struct {
	Host, Regiao, Chave, Segredo string
	TLS                          bool
}

// DoAmbiente reads S3_ENDPOINT, S3_REGIAO, AWS_ACCESS_KEY_ID and AWS_SECRET_ACCESS_KEY.
func DoAmbiente() (Configuracao, error) {
	endereco, err := url.Parse(os.Getenv("S3_ENDPOINT"))
	if err != nil || endereco.Host == "" {
		return Configuracao{}, errors.New("S3_ENDPOINT deve ser um endereço como http://armazenamento:8333")
	}
	c := Configuracao{Host: endereco.Host, TLS: endereco.Scheme == "https", Regiao: os.Getenv("S3_REGIAO"),
		Chave: os.Getenv("AWS_ACCESS_KEY_ID"), Segredo: os.Getenv("AWS_SECRET_ACCESS_KEY")}
	if c.Chave == "" || c.Segredo == "" {
		return Configuracao{}, errors.New("faltam AWS_ACCESS_KEY_ID e AWS_SECRET_ACCESS_KEY do domínio")
	}
	return c, nil
}

// Armazem is the storage as seen by one domain.
type Armazem struct {
	cliente *minio.Client
	regiao  string
	// Chave is the identity recorded in the publications.
	Chave string
}

// Novo connects to the storage.
func Novo(c Configuracao) (*Armazem, error) {
	cliente, err := minio.New(c.Host, &minio.Options{Creds: credentials.NewStaticV4(c.Chave, c.Segredo, ""),
		Secure: c.TLS, Region: c.Regiao, BucketLookup: minio.BucketLookupPath})
	return &Armazem{cliente, c.Regiao, c.Chave}, err
}

// Listar returns the keys under a prefix, in order.
func (a *Armazem) Listar(ctx context.Context, bucket, prefixo string) (chaves []string, err error) {
	for objeto := range a.cliente.ListObjects(ctx, bucket, minio.ListObjectsOptions{Prefix: prefixo, Recursive: true}) {
		if objeto.Err != nil {
			return nil, traduzir(objeto.Err, bucket, prefixo)
		}
		chaves = append(chaves, objeto.Key)
	}
	return chaves, nil
}

// Ler returns the content of an object.
func (a *Armazem) Ler(ctx context.Context, bucket, chave string) ([]byte, error) {
	objeto, err := a.cliente.GetObject(ctx, bucket, chave, minio.GetObjectOptions{})
	if err != nil {
		return nil, traduzir(err, bucket, chave)
	}
	defer func() { _ = objeto.Close() }()
	conteudo, err := io.ReadAll(objeto)
	return conteudo, traduzir(err, bucket, chave)
}

// Gravar writes a small object.
func (a *Armazem) Gravar(ctx context.Context, bucket, chave string, conteudo []byte) error {
	_, err := a.cliente.PutObject(ctx, bucket, chave, bytes.NewReader(conteudo), int64(len(conteudo)), minio.PutObjectOptions{})
	return traduzir(err, bucket, chave)
}

// Enviar writes a file from the disk.
func (a *Armazem) Enviar(ctx context.Context, bucket, chave, arquivo string) error {
	_, err := a.cliente.FPutObject(ctx, bucket, chave, arquivo, minio.PutObjectOptions{ContentType: "application/vnd.apache.parquet"})
	return traduzir(err, bucket, chave)
}

// Remover deletes an object.
func (a *Armazem) Remover(ctx context.Context, bucket, chave string) error {
	return traduzir(a.cliente.RemoveObject(ctx, bucket, chave, minio.RemoveObjectOptions{}), bucket, chave)
}

// GarantirBucket creates the bucket when it does not exist. Only the platform may do it.
func (a *Armazem) GarantirBucket(ctx context.Context, bucket string) error {
	existe, err := a.cliente.BucketExists(ctx, bucket)
	if err != nil || existe {
		return traduzir(err, bucket, "")
	}
	return traduzir(a.cliente.MakeBucket(ctx, bucket, minio.MakeBucketOptions{Region: a.regiao}), bucket, "")
}

func traduzir(err error, bucket, chave string) error {
	if err == nil {
		return nil
	}
	if codigo := minio.ToErrorResponse(err).Code; codigo == minio.AccessDenied {
		return fmt.Errorf("%w: s3://%s/%s", ErrNegado, bucket, chave)
	}
	return fmt.Errorf("s3://%s/%s: %w", bucket, chave, err)
}
