package br.pucminas.martelo.aplicacao;

import java.math.BigDecimal;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.pucminas.martelo.aplicacao.portas.Leiloes;
import br.pucminas.martelo.aplicacao.portas.Lotes;
import br.pucminas.martelo.dominio.CadastroLote;
import br.pucminas.martelo.dominio.CodigoErro;
import br.pucminas.martelo.dominio.ErroDePregao;
import br.pucminas.martelo.dominio.EstadoPregao;
import br.pucminas.martelo.dominio.Leilao;
import br.pucminas.martelo.dominio.Lote;
import br.pucminas.martelo.dominio.StatusLeilao;

/** What the operator registers before the auction. */
@Service
public class GestaoDeLeiloes {

    private static final String ALFABETO = "23456789abcdefghjkmnpqrstuvwxyz";
    private static final int TAMANHO_DO_CODIGO = 8;
    private static final SecureRandom ALEATORIO = new SecureRandom();

    private final Leiloes leiloes;
    private final Lotes lotes;

    GestaoDeLeiloes(Leiloes leiloes, Lotes lotes) {
        this.leiloes = leiloes;
        this.lotes = lotes;
    }

    @Transactional
    public Leilao criar(String nome, Instant inicio, BigDecimal comissaoPercentual) {
        Leilao leilao = new Leilao(UUID.randomUUID(), novoCodigo(), nome, inicio, comissaoPercentual,
                StatusLeilao.AGENDADO);
        leiloes.incluir(leilao);
        return leilao;
    }

    @Transactional
    public Lote incluirLote(String codigo, CadastroLote cadastro) {
        Leilao leilao = travar(codigo);
        if (leilao.status() == StatusLeilao.ENCERRADO) {
            throw new ErroDePregao(CodigoErro.ESTADO_INVALIDO);
        }
        Lote lote = new Lote(UUID.randomUUID(), leilao, cadastro, EstadoPregao.inicial());
        if (!lotes.incluir(lote)) {
            throw new ErroDePregao(CodigoErro.LOTE_JA_CADASTRADO);
        }
        return lote;
    }

    @Transactional
    public Leilao encerrar(String codigo) {
        Leilao leilao = travar(codigo);
        if (lotes.algumEmPregao(leilao.id())) {
            throw new ErroDePregao(CodigoErro.OUTRO_LOTE_EM_PREGAO);
        }
        Leilao encerrado = leilao.encerrar();
        leiloes.atualizar(encerrado);
        return encerrado;
    }

    private Leilao travar(String codigo) {
        return leiloes.travar(codigo).orElseThrow(() -> new ErroDePregao(CodigoErro.LEILAO_NAO_ENCONTRADO));
    }

    private static String novoCodigo() {
        StringBuilder codigo = new StringBuilder("le_");
        ALEATORIO.ints(TAMANHO_DO_CODIGO, 0, ALFABETO.length()).mapToObj(ALFABETO::charAt).forEach(codigo::append);
        return codigo.toString();
    }
}
