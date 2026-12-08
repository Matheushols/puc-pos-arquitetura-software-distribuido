package br.pucminas.volta.antifraude.consumidores;

import br.pucminas.volta.antifraude.aplicacao.AvaliacaoDeCompras;
import br.pucminas.volta.eventos.compras.CompraRegistrada;
import br.pucminas.volta.mensageria.consumo.Assinante;
import br.pucminas.volta.mensageria.consumo.Rotas;
import org.springframework.stereotype.Component;

/** Antifraude listens to {@code compras} and only cares about new purchases. */
@Component
class OuvinteDeCompras implements Assinante {

    private final Rotas rotas;

    OuvinteDeCompras(AvaliacaoDeCompras avaliacao) {
        this.rotas = Rotas.doConsumidor("antifraude").quando(CompraRegistrada.class, avaliacao::avaliar);
    }

    @Override
    public Rotas rotas() {
        return rotas;
    }
}
