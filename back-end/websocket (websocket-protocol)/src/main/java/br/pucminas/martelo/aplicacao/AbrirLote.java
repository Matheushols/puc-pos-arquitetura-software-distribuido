package br.pucminas.martelo.aplicacao;

import java.time.Clock;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.pucminas.martelo.aplicacao.portas.Leiloes;
import br.pucminas.martelo.aplicacao.portas.Lotes;
import br.pucminas.martelo.dominio.CodigoErro;
import br.pucminas.martelo.dominio.ErroDePregao;
import br.pucminas.martelo.dominio.Leilao;
import br.pucminas.martelo.dominio.Lote;

@Service
public class AbrirLote {

    private final Leiloes leiloes;
    private final Lotes lotes;
    private final RegistroDoPregao registro;
    private final Clock relogio;

    AbrirLote(Leiloes leiloes, Lotes lotes, RegistroDoPregao registro, Clock relogio) {
        this.leiloes = leiloes;
        this.lotes = lotes;
        this.registro = registro;
        this.relogio = relogio;
    }

    @Transactional
    public void executar(String codigo, int numero) {
        Leilao leilao = leiloes.travar(codigo)
                .orElseThrow(() -> new ErroDePregao(CodigoErro.LEILAO_NAO_ENCONTRADO));
        if (lotes.algumEmPregao(leilao.id())) {
            throw new ErroDePregao(CodigoErro.OUTRO_LOTE_EM_PREGAO);
        }
        leiloes.atualizar(leilao.iniciar());
        Lote lote = lotes.travar(codigo, numero)
                .orElseThrow(() -> new ErroDePregao(CodigoErro.LOTE_NAO_ENCONTRADO));
        registro.registrar(lote, lote.abrir(relogio.instant()));
    }
}
