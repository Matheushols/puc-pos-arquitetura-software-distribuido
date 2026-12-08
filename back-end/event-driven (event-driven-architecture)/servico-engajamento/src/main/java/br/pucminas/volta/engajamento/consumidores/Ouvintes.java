package br.pucminas.volta.engajamento.consumidores;

import br.pucminas.volta.engajamento.aplicacao.ReacoesDoEngajamento;
import br.pucminas.volta.eventos.carteira.UsuarioCadastrado;
import br.pucminas.volta.eventos.compras.CompraConfirmada;
import br.pucminas.volta.mensageria.consumo.Assinante;
import br.pucminas.volta.mensageria.consumo.Rotas;
import org.springframework.stereotype.Component;

/** Engajamento listens to {@code compras} and {@code carteira} (section 7.3). */
@Component
class Ouvintes implements Assinante {

    private final Rotas rotas;

    Ouvintes(ReacoesDoEngajamento reacoes) {
        this.rotas = Rotas.doConsumidor("engajamento")
                .quando(UsuarioCadastrado.class, reacoes::usuarioCadastrado)
                .quando(CompraConfirmada.class, reacoes::compraConfirmada);
    }

    @Override
    public Rotas rotas() {
        return rotas;
    }
}
