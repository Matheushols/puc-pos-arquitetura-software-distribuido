package br.pucminas.balcao.catalogo.legado;

import br.pucminas.balcao.catalogo.busca.IndiceDeProdutos;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.Map;
import java.util.function.Function;

/** The change data capture of PRODUTO and PRECO (section 7.3). */
@Component
public class OuvintesDoLegado {

    private final ObjectMapper json;
    private final IndiceDeProdutos indice;

    OuvintesDoLegado(ObjectMapper json, IndiceDeProdutos indice) {
        this.json = json;
        this.indice = indice;
    }

    private record Mudanca(String sku, Map<String, Object> campos, long posicao) {
    }

    @KafkaListener(topics = "legado.public.produto")
    public void produto(@Payload(required = false) String mensagem) {
        if (mensagem != null) {
            Mudanca mudanca = ler(mensagem, TradutorDoProduto::produto, Map.of("ativo", false));
            indice.atualizarProduto(mudanca.sku(), mudanca.campos(), mudanca.posicao());
        }
    }

    @KafkaListener(topics = "legado.public.preco")
    public void preco(@Payload(required = false) String mensagem) {
        if (mensagem != null) {
            Mudanca mudanca = ler(mensagem, linha -> Map.of("preco",
                    TradutorDoProduto.preco(new BigDecimal(linha.required("vl_preco").asText()))), semPreco());
            indice.atualizarPreco(mudanca.sku(), mudanca.campos(), mudanca.posicao());
        }
    }

    private static Map<String, Object> semPreco() {
        return Collections.singletonMap("preco", null);
    }

    private Mudanca ler(String mensagem, Function<JsonNode, Map<String, Object>> tradutor,
                        Map<String, Object> seApagada) {
        try {
            JsonNode envelope = json.readTree(mensagem);
            boolean apagada = "d".equals(envelope.required("op").asText());
            JsonNode linha = envelope.required(apagada ? "before" : "after");
            return new Mudanca(linha.required("cd_ean").asText(), apagada ? seApagada : tradutor.apply(linha),
                    envelope.required("source").required("lsn").asLong());
        } catch (JsonProcessingException | RuntimeException erro) {
            throw new MudancaInvalidaException(erro);
        }
    }
}
