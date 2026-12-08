package br.pucminas.volta.carteira.consumidores;

import br.pucminas.volta.carteira.aplicacao.ReacoesDaCarteira;
import br.pucminas.volta.eventos.cashback.CashbackEstornado;
import br.pucminas.volta.eventos.cashback.CashbackLiberado;
import br.pucminas.volta.eventos.cashback.CashbackPendenteCriado;
import br.pucminas.volta.eventos.engajamento.BonusIndicacaoConcedido;
import br.pucminas.volta.mensageria.consumo.Assinante;
import br.pucminas.volta.mensageria.consumo.Rotas;
import org.springframework.stereotype.Component;

/** Carteira listens to {@code cashback} and {@code engajamento} (section 7.3). */
@Component
class Ouvintes implements Assinante {

    private final Rotas rotas;

    Ouvintes(ReacoesDaCarteira reacoes) {
        this.rotas = Rotas.doConsumidor("carteira")
                .quando(CashbackPendenteCriado.class, reacoes::cashbackPendente)
                .quando(CashbackLiberado.class, reacoes::cashbackLiberado)
                .quando(CashbackEstornado.class, reacoes::cashbackEstornado)
                .quando(BonusIndicacaoConcedido.class, reacoes::bonusIndicacao);
    }

    @Override
    public Rotas rotas() {
        return rotas;
    }
}
