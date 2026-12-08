package br.pucminas.volta.cashback.consumidores;

import br.pucminas.volta.cashback.aplicacao.ReacoesDoCashback;
import br.pucminas.volta.eventos.antifraude.AnaliseConcluida;
import br.pucminas.volta.eventos.antifraude.CompraAvaliada;
import br.pucminas.volta.eventos.compras.CompraCancelada;
import br.pucminas.volta.eventos.compras.CompraConfirmada;
import br.pucminas.volta.eventos.compras.CompraRegistrada;
import br.pucminas.volta.eventos.engajamento.NivelAlterado;
import br.pucminas.volta.mensageria.consumo.Assinante;
import br.pucminas.volta.mensageria.consumo.Rotas;
import org.springframework.stereotype.Component;

/** The three topics Cashback subscribes to (section 7.3), one listener each, all as the consumer "cashback". */
@Component
class Ouvintes implements Assinante {

    private final Rotas rotas;

    Ouvintes(ReacoesDoCashback reacoes) {
        this.rotas = Rotas.doConsumidor("cashback")
                .quando(CompraRegistrada.class, reacoes::compraRegistrada)
                .quando(CompraConfirmada.class, reacoes::compraConfirmada)
                .quando(CompraCancelada.class, reacoes::compraCancelada)
                .quando(CompraAvaliada.class, reacoes::compraAvaliada)
                .quando(AnaliseConcluida.class, reacoes::analiseConcluida)
                .quando(NivelAlterado.class, reacoes::nivelAlterado);
    }

    @Override
    public Rotas rotas() {
        return rotas;
    }
}
