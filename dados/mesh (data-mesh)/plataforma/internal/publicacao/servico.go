package publicacao

import (
	"context"
	"errors"
	"fmt"
	"io/fs"
	"os"
	"path/filepath"
	"slices"
	"strings"

	"cuidar/plataforma/internal/analitico"
	"cuidar/plataforma/internal/armazenamento"
	"cuidar/plataforma/internal/contrato"
	"cuidar/plataforma/internal/dominio"
	"cuidar/plataforma/internal/politicas"
	"cuidar/plataforma/internal/qualidade"
	"cuidar/plataforma/internal/registro"
	"cuidar/plataforma/internal/relogio"
)

// Servico runs the commands of one domain.
type Servico struct {
	Dominio   dominio.Dominio
	Dominios  dominio.Dominios
	Politicas politicas.Politicas
	Registro  *registro.Registro
	Armazem   *armazenamento.Armazem
	S3        armazenamento.Configuracao
	Origem    string
	Segredo   string
	Agora     relogio.Relogio
}

// Recusa is a publication stopped by a rule, and not by a failure.
type Recusa struct {
	Motivo   string
	Detalhes []string
}

func (r *Recusa) Error() string {
	return "RECUSADO " + r.Motivo + ":\n  - " + strings.Join(r.Detalhes, "\n  - ")
}

// Compatibilidade is the result of comparing a contract with the published one.
type Compatibilidade struct {
	contrato.Comparacao
	Primeira bool
	Afetados []registro.Consumo
}

// Validar evaluates the policies on the contract alone.
func (s *Servico) Validar(ctx context.Context, c *contrato.Contrato) error {
	return s.avaliar(ctx, c, nil)
}

func (s *Servico) avaliar(ctx context.Context, c *contrato.Contrato, comparacao *contrato.Comparacao) error {
	documento, err := c.Generico()
	if err != nil {
		return err
	}
	delete(documento, "mudanca")
	if comparacao != nil {
		documento["mudanca"] = comparacao.ParaPoliticas()
	}
	violacoes, err := s.Politicas.Avaliar(ctx, documento)
	if err != nil {
		return err
	}
	if len(violacoes) == 0 {
		return nil
	}
	recusa := &Recusa{Motivo: "pelas políticas"}
	for _, v := range violacoes {
		recusa.Detalhes = append(recusa.Detalhes, v.String())
	}
	return recusa
}

// Comparar finds the published contract and says who is affected by the changes.
func (s *Servico) Comparar(malha *registro.Malha, novo *contrato.Contrato) (Compatibilidade, error) {
	base, existe := malha.Base(novo.ID, novo.Versao.Maior)
	if !existe {
		return Compatibilidade{Primeira: true}, nil
	}
	antigo, err := base.LerContrato()
	if err != nil {
		return Compatibilidade{}, err
	}
	resultado := Compatibilidade{Comparacao: contrato.Comparar(antigo, novo)}
	for _, c := range malha.Consumidores(novo.ID) {
		if c.Maior == antigo.Versao.Maior && resultado.Afeta(c.Campos) {
			resultado.Afetados = append(resultado.Afetados, c)
		}
	}
	return resultado, nil
}

// Construcao is a built product, still in a temporary folder.
type Construcao struct {
	Pasta        string
	Linhas       int64
	Verificacoes []registro.Resultado
	Entradas     []registro.Entrada
}

// Descartar deletes the temporary files.
func (c *Construcao) Descartar() { _ = os.RemoveAll(c.Pasta) }

// Construir runs the transformation, writes Parquet to a temporary folder and measures the quality.
func (s *Servico) Construir(ctx context.Context, malha *registro.Malha, p *Produto) (*Construcao, error) {
	pasta, err := os.MkdirTemp("", "malha-")
	if err != nil {
		return nil, err
	}
	c := &Construcao{Pasta: pasta}
	if err := s.construirEm(ctx, malha, p, c); err != nil {
		c.Descartar()
		return nil, err
	}
	return c, nil
}

func (s *Servico) construirEm(ctx context.Context, malha *registro.Malha, p *Produto, c *Construcao) error {
	localizar := func(id string) (analitico.Fonte, error) {
		fonte, entrada, err := s.localizar(malha, id, p.Contrato.ID)
		if err == nil && !slices.Contains(c.Entradas, entrada) {
			c.Entradas = append(c.Entradas, entrada)
		}
		return fonte, err
	}
	transformacao, err := analitico.ResolverProdutos(p.Transformacao, localizar)
	if err != nil {
		return err
	}
	apoio, err := analitico.ResolverProdutos(p.Apoio, localizar)
	if err != nil {
		return err
	}
	motor, err := s.abrirMotor(ctx, p.Contrato.ID, p.LeOrigem())
	if err != nil {
		return err
	}
	defer func() { _ = motor.Fechar() }()

	tabela := p.Contrato.Tabela()
	if err := motor.Executar(ctx, comandoCopia(tabela, transformacao, c.Pasta)); err != nil {
		return fmt.Errorf("%s: %w", ArquivoTransformacao, err)
	}
	if arquivos, err := parquets(c.Pasta); err != nil || len(arquivos) == 0 {
		return errors.Join(err, errors.New("a transformação não devolveu nenhuma linha: nada a publicar"))
	}
	if err := motor.Executar(ctx, fmt.Sprintf("CREATE VIEW %s AS SELECT * FROM %s", tabela.Nome, analitico.LerParquet(c.Pasta))); err != nil {
		return err
	}
	linhas, err := motor.Numero(ctx, "SELECT COUNT(*) FROM "+tabela.Nome)
	if err != nil {
		return err
	}
	if c.Linhas = int64(linhas); c.Linhas == 0 {
		return errors.New("a transformação não devolveu nenhuma linha: nada a publicar")
	}
	if err := qualidade.ConferirEsquema(ctx, motor, tabela); err != nil {
		return err
	}
	if apoio != "" {
		if err := motor.Executar(ctx, apoio); err != nil {
			return fmt.Errorf("%s: %w", ArquivoApoio, err)
		}
	}
	c.Verificacoes, err = qualidade.Medir(ctx, motor, tabela)
	return err
}

func comandoCopia(tabela contrato.Tabela, transformacao, pasta string) string {
	pasta = filepath.ToSlash(pasta)
	destino, opcoes := pasta+"/parte-0.parquet", ""
	if i := slices.IndexFunc(tabela.Campos, func(c contrato.Campo) bool { return c.Particionado }); i >= 0 {
		destino, opcoes = pasta, fmt.Sprintf(", PARTITION_BY (%s), FILENAME_PATTERN 'parte-{i}', OVERWRITE_OR_IGNORE", tabela.Campos[i].Nome)
	}
	return fmt.Sprintf("COPY (%s\n) TO '%s' (FORMAT parquet, COMPRESSION zstd%s)", analitico.Limpar(transformacao), destino, opcoes)
}

func parquets(pasta string) (arquivos []string, err error) {
	err = filepath.WalkDir(pasta, func(caminho string, d fs.DirEntry, err error) error {
		if err == nil && !d.IsDir() && strings.HasSuffix(caminho, ".parquet") {
			relativo, _ := filepath.Rel(pasta, caminho)
			arquivos = append(arquivos, filepath.ToSlash(relativo))
		}
		return err
	})
	return arquivos, err
}

// localizar finds the version of a product that this domain may read. uso is the product that needs it.
func (s *Servico) localizar(malha *registro.Malha, id, uso string) (analitico.Fonte, registro.Entrada, error) {
	dono, err := s.Dominios.DoProduto(id)
	if err != nil {
		return analitico.Fonte{}, registro.Entrada{}, err
	}
	nome := strings.TrimPrefix(id, dono.Bucket+".")
	maiores := malha.Maiores(id)
	if len(maiores) == 0 {
		return analitico.Fonte{}, registro.Entrada{}, fmt.Errorf("%s ainda não foi publicado", id)
	}
	maior, campos := maiores[len(maiores)-1], []string(nil)
	if dono.Nome != s.Dominio.Nome {
		consumo, existe := malha.ConsumoDe(s.Dominio.Nome, id, uso)
		if !existe {
			return analitico.Fonte{}, registro.Entrada{}, fmt.Errorf("%s não é consumidor de %s. Registre com: malha consumir %s", s.Dominio.Nome, id, id)
		}
		if maior, campos = consumo.Maior, consumo.Campos; !slices.Contains(maiores, maior) {
			return analitico.Fonte{}, registro.Entrada{}, fmt.Errorf("a v%d de %s foi retirada. Registre o consumo da versão atual com: malha consumir %s", maior, id, id)
		}
	}
	return analitico.Fonte{Local: contrato.Local(dono.Bucket, nome, maior), Campos: campos}, registro.Entrada{Produto: id, Maior: maior}, nil
}

func (s *Servico) abrirMotor(ctx context.Context, produto string, leOrigem bool) (*analitico.Motor, error) {
	opcoes := analitico.Opcoes{S3: &s.S3, Hoje: s.Agora().Em, Segredo: s.Segredo, Produto: produto}
	if leOrigem {
		if s.Origem == "" {
			return nil, errors.New("o produto lê a origem, mas ORIGENS_URL não foi definida para este domínio")
		}
		opcoes.Origem = s.Origem
	}
	return analitico.Abrir(ctx, opcoes)
}

// Consultar runs a query of the domain over the products that it may read.
func (s *Servico) Consultar(ctx context.Context, consulta, produto string) ([]string, [][]string, error) {
	malha, err := s.Registro.Carregar(ctx)
	if err != nil {
		return nil, nil, err
	}
	resolvida, err := analitico.ResolverProdutos(consulta, func(id string) (analitico.Fonte, error) {
		fonte, _, err := s.localizar(malha, id, produto)
		return fonte, err
	})
	if err != nil {
		return nil, nil, err
	}
	motor, err := s.abrirMotor(ctx, produto, analitico.LeOrigem(consulta))
	if err != nil {
		return nil, nil, err
	}
	defer func() { _ = motor.Fechar() }()
	return motor.Linhas(ctx, resolvida)
}

// Publicado is what a publication did.
type Publicado struct {
	registro.Publicacao
	Avisados []registro.Consumo
}

// Publicar runs every step. Nothing reaches the storage before the policies, the compatibility and the quality pass.
func (s *Servico) Publicar(ctx context.Context, p *Produto) (*Publicado, error) {
	c := p.Contrato
	if c.Status != contrato.StatusAtivo {
		return nil, &Recusa{"pelo contrato", []string{"só um contrato com status: active pode ser publicado"}}
	}
	malha, err := s.Registro.Carregar(ctx)
	if err != nil {
		return nil, err
	}
	if malha.Retirada(c.ID, c.Versao.Maior) {
		return nil, &Recusa{"pelo contrato", []string{fmt.Sprintf("a v%d foi retirada", c.Versao.Maior)}}
	}
	compatibilidade, err := s.Comparar(malha, c)
	if err != nil {
		return nil, err
	}
	var comparacao *contrato.Comparacao
	if !compatibilidade.Primeira {
		comparacao = &compatibilidade.Comparacao
	}
	if err := s.avaliar(ctx, c, comparacao); err != nil {
		return nil, err
	}
	construcao, err := s.Construir(ctx, malha, p)
	if err != nil {
		return nil, err
	}
	defer construcao.Descartar()
	if err := Reprovacoes(construcao.Verificacoes); err != nil {
		return nil, err
	}
	if err := s.enviar(ctx, p, construcao.Pasta); err != nil {
		return nil, err
	}
	return s.registrar(ctx, malha, p, compatibilidade, construcao)
}

// Reprovacoes turns the failed rules into a refusal.
func Reprovacoes(resultados []registro.Resultado) error {
	if qualidade.Aprovado(resultados) {
		return nil
	}
	recusa := &Recusa{Motivo: "pela qualidade"}
	for _, r := range resultados {
		if !r.Aprovada {
			recusa.Detalhes = append(recusa.Detalhes, fmt.Sprintf("%s: %v (esperado %s)", r.Verificacao, r.Valor, r.Esperado))
		}
	}
	return recusa
}

// enviar writes the new files and then deletes the ones that the new version of the data does not have.
func (s *Servico) enviar(ctx context.Context, p *Produto, pasta string) error {
	arquivos, err := parquets(pasta)
	if err != nil {
		return err
	}
	prefixo := fmt.Sprintf("%s/v%d/", p.Nome, p.Contrato.Versao.Maior)
	antigas, err := s.Armazem.Listar(ctx, p.Dominio.Bucket, prefixo)
	if err != nil {
		return err
	}
	for _, arquivo := range arquivos {
		if err := s.Armazem.Enviar(ctx, p.Dominio.Bucket, prefixo+arquivo, filepath.Join(pasta, filepath.FromSlash(arquivo))); err != nil {
			return err
		}
	}
	for _, antiga := range antigas {
		if !slices.Contains(arquivos, strings.TrimPrefix(antiga, prefixo)) {
			if err := s.Armazem.Remover(ctx, p.Dominio.Bucket, antiga); err != nil {
				return err
			}
		}
	}
	return nil
}

func (s *Servico) registrar(ctx context.Context, malha *registro.Malha, p *Produto, compat Compatibilidade, construcao *Construcao) (*Publicado, error) {
	c, agora := p.Contrato, s.Agora()
	resultado := &Publicado{}
	ultima, existe := malha.Ultima(c.ID, c.Versao.Maior)
	if !existe || ultima.Versao != c.Versao.String() {
		mudancas := make([]string, 0, len(compat.Mudancas))
		for _, m := range compat.Mudancas {
			mudancas = append(mudancas, m.Descricao)
		}
		versao := registro.Versao{Produto: c.ID, Versao: c.Versao.String(), Contrato: string(c.Documento), Hash: c.Hash(),
			Mudancas: mudancas, AprovadaEm: agora.Em, Ordem: agora.Ordem}
		if err := s.Registro.GravarVersao(ctx, versao); err != nil {
			return nil, err
		}
		resultado.Avisados = malha.Consumidores(c.ID)
	}
	pacotes, err := s.Politicas.Pacotes()
	if err != nil {
		return nil, err
	}
	resultado.Publicacao = registro.Publicacao{Produto: c.ID, Versao: c.Versao.String(), Maior: c.Versao.Maior, Caminho: p.Local(),
		Linhas: construcao.Linhas, PublicadoPor: s.Armazem.Chave, Politicas: pacotes, Verificacoes: construcao.Verificacoes,
		Entradas: construcao.Entradas, PublicadaEm: agora.Em, Ordem: agora.Ordem}
	return resultado, s.Registro.GravarPublicacao(ctx, resultado.Publicacao)
}
