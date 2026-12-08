package br.pucminas.volta.mensageria.teste;

import br.pucminas.volta.eventos.Causa;
import br.pucminas.volta.eventos.Envelope;
import br.pucminas.volta.eventos.compras.CompraCancelada;
import br.pucminas.volta.eventos.compras.CompraRegistrada;
import br.pucminas.volta.mensageria.consumo.Assinante;
import br.pucminas.volta.mensageria.consumo.EventoRejeitadoException;
import br.pucminas.volta.mensageria.consumo.Rotas;
import br.pucminas.volta.mensageria.publicacao.Publicador;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Applies {@code CompraRegistrada} by writing a row and publishing a reaction. The order number drives failures:
 * FALHA-UMA fails once, REJEITADA breaks a state rule.
 */
@Component
class ConsumidorDeTeste implements Assinante {

    private final JdbcTemplate jdbc;
    private final Publicador publicador;
    private final Set<UUID> jaFalharam = ConcurrentHashMap.newKeySet();
    private final Rotas rotas;

    ConsumidorDeTeste(JdbcTemplate jdbc, Publicador publicador) {
        this.jdbc = jdbc;
        this.publicador = publicador;
        this.rotas = Rotas.doConsumidor("teste").quando(CompraRegistrada.class, this::aplicar);
    }

    @Override
    public Rotas rotas() {
        return rotas;
    }

    private void aplicar(Envelope<CompraRegistrada> evento) {
        CompraRegistrada compra = evento.dados();
        jdbc.update("INSERT INTO efeito (evento_id, compra_id, pedido) VALUES (?, ?, ?)",
                evento.eventoId(), compra.compraId(), compra.pedidoLoja());
        publicador.publicar(new CompraCancelada(compra.compraId(), compra.usuarioId(), "reação de teste"),
                Causa.de(evento));
        switch (compra.pedidoLoja()) {
            case "FALHA-UMA" -> {
                if (jaFalharam.add(evento.eventoId())) {
                    throw new IllegalStateException("Banco indisponível por um instante.");
                }
            }
            case "REJEITADA" -> throw new EventoRejeitadoException("Regra de estado violada.");
            default -> {
            }
        }
    }
}
