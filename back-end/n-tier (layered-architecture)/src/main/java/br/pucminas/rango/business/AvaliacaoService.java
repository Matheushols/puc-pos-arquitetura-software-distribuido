package br.pucminas.rango.business;

import br.pucminas.rango.business.regras.PoliticaAvaliacao;
import br.pucminas.rango.model.Avaliacao;
import br.pucminas.rango.model.Pedido;
import br.pucminas.rango.model.Restaurante;
import br.pucminas.rango.persistence.AvaliacaoRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;

@Service
public class AvaliacaoService {

    private final PedidoService pedidos;
    private final AvaliacaoRepository avaliacoes;
    private final PoliticaAvaliacao politica;
    private final Clock relogio;

    public AvaliacaoService(PedidoService pedidos, AvaliacaoRepository avaliacoes,
                            PoliticaAvaliacao politica, Clock relogio) {
        this.pedidos = pedidos;
        this.avaliacoes = avaliacoes;
        this.politica = politica;
        this.relogio = relogio;
    }

    /** RF17: rates a delivered order and updates the restaurant's average. */
    @Transactional
    public Avaliacao avaliar(Long pedidoId, int nota, String comentario) {
        Pedido pedido = pedidos.buscar(pedidoId);
        Instant agora = relogio.instant();
        politica.validar(pedido, avaliacoes.existsByPedidoId(pedidoId), nota, comentario, agora);

        Restaurante restaurante = pedido.getRestaurante();
        restaurante.registrarAvaliacao(
                politica.novaMedia(restaurante.getNotaMedia(), restaurante.getTotalAvaliacoes(), nota));
        return avaliacoes.save(new Avaliacao(pedido, nota, comentario, agora));
    }
}
