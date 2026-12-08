package br.pucminas.volta.mensageria.teste;

import br.pucminas.volta.eventos.Causa;
import br.pucminas.volta.eventos.Envelope;
import br.pucminas.volta.eventos.compras.CompraCancelada;
import br.pucminas.volta.eventos.compras.CompraRegistrada;
import br.pucminas.volta.mensageria.consumo.EventoRejeitadoException;
import br.pucminas.volta.mensageria.consumo.ReceptorDeEventos;
import br.pucminas.volta.mensageria.consumo.Rotas;
import br.pucminas.volta.mensageria.outbox.Publicador;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Applies {@code CompraRegistrada} by writing a row and publishing a reaction. The order number drives failures:
 * FALHA-UMA fails once, SEMPRE-FALHA always fails, REJEITADA breaks a state rule until the test "fixes" it.
 */
@Component
class ConsumidorDeTeste {

    private final ReceptorDeEventos receptor;
    private final JdbcTemplate jdbc;
    private final Publicador publicador;
    private final Set<UUID> jaFalharam = ConcurrentHashMap.newKeySet();
    private final Rotas rotas;
    volatile boolean consertado;

    ConsumidorDeTeste(ReceptorDeEventos receptor, JdbcTemplate jdbc, Publicador publicador) {
        this.receptor = receptor;
        this.jdbc = jdbc;
        this.publicador = publicador;
        this.rotas = Rotas.doConsumidor("teste").quando(CompraRegistrada.class, this::aplicar);
    }

    @KafkaListener(topics = "compras")
    void receber(ConsumerRecord<String, String> registro) {
        receptor.receber(registro, rotas);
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
            case "SEMPRE-FALHA" -> throw new IllegalStateException("Banco indisponível.");
            case "REJEITADA" -> {
                if (!consertado) {
                    throw new EventoRejeitadoException("Regra de estado violada.");
                }
            }
            default -> {
            }
        }
    }
}
