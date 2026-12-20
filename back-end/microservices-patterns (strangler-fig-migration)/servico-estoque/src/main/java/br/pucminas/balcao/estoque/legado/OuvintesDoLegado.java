package br.pucminas.balcao.estoque.legado;

import br.pucminas.balcao.estoque.consulta.AtrasoDoCdc;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Component;

import java.time.Instant;

/** The topics of the change data capture (section 7.3). */
@Component
public class OuvintesDoLegado {

    private final ObjectMapper json;
    private final EstoqueDoLegado estoque;
    private final AtrasoDoCdc atraso;

    OuvintesDoLegado(ObjectMapper json, EstoqueDoLegado estoque, AtrasoDoCdc atraso) {
        this.json = json;
        this.estoque = estoque;
        this.atraso = atraso;
    }

    @KafkaListener(topics = "legado.public.estoque_loja")
    public void estoque(@Payload(required = false) String mensagem) {
        if (mensagem != null) {
            MudancaDoLegado mudanca = MudancaDoLegado.ler(json, mensagem);
            estoque.movimento(mudanca);
            atraso.recebido(mudanca.instante());
        }
    }

    @KafkaListener(topics = "legado.public.produto")
    public void produto(@Payload(required = false) String mensagem) {
        if (mensagem != null) {
            estoque.produto(MudancaDoLegado.ler(json, mensagem));
        }
    }

    /** Debezium beats every few seconds even when nobody sells, so silence means the capture has stopped. */
    @KafkaListener(topics = "__debezium-heartbeat.legado")
    public void batimento(String mensagem) throws Exception {
        atraso.batimento(Instant.ofEpochMilli(json.readTree(mensagem).required("ts_ms").asLong()));
    }
}
