package br.pucminas.martelo.tempo_real.protocolo;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;
import java.util.regex.Pattern;

import org.springframework.stereotype.Component;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.ObjectReader;

import br.pucminas.martelo.dominio.CodigoErro;
import br.pucminas.martelo.dominio.ErroDePregao;

/** Typed reading: only the known fields, each one with its format. Anything else is MENSAGEM_INVALIDA. */
@Component
public class LeitorMensagens {

    private static final Pattern LEILAO = Pattern.compile("le_[0-9A-Za-z]{1,17}");
    private static final Pattern DINHEIRO = Pattern.compile("\\d{1,9}(\\.\\d{1,2})?");
    private static final Pattern ID_CLIENTE = Pattern.compile("[0-9A-Za-z._:-]{1,64}");
    private static final int MAXIMO_DE_LOTES = 500;

    private final ObjectReader json;

    LeitorMensagens(ObjectMapper json) {
        this.json = json.reader().with(DeserializationFeature.FAIL_ON_TRAILING_TOKENS);
    }

    public MensagemCliente ler(String texto) {
        JsonNode mensagem = interpretar(texto);
        String leilao = texto(mensagem, "leilao", LEILAO);
        return switch (mensagem.path("tipo").asText()) {
            case "ENTRAR" -> new MensagemCliente.Entrar(leilao, ultimaSequencia(mensagem.path("dados")));
            case "SAIR" -> new MensagemCliente.Sair(leilao);
            case "DAR_LANCE" -> darLance(leilao, mensagem);
            case "ABRIR_LOTE", "PAUSAR_LOTE", "RETOMAR_LOTE", "ENCERRAR_LOTE" -> new MensagemCliente.Conduzir(
                    MensagemCliente.Comando.valueOf(mensagem.path("tipo").asText()), leilao, lote(mensagem));
            default -> throw invalida();
        };
    }

    private MensagemCliente darLance(String leilao, JsonNode mensagem) {
        JsonNode dados = mensagem.path("dados");
        BigDecimal valor = new BigDecimal(texto(dados, "valor", DINHEIRO)).setScale(2);
        JsonNode conhecida = dados.path("seqConhecida");
        return new MensagemCliente.DarLance(leilao, lote(mensagem), valor, texto(dados, "idCliente", ID_CLIENTE),
                conhecida.isMissingNode() || conhecida.isNull() ? null : sequencia(conhecida));
    }

    private static Map<Integer, Long> ultimaSequencia(JsonNode dados) {
        JsonNode porLote = dados.path("ultimaSequencia");
        if (porLote.isMissingNode() || porLote.isNull()) {
            return Map.of();
        }
        if (!porLote.isObject() || porLote.size() > MAXIMO_DE_LOTES) {
            throw invalida();
        }
        Map<Integer, Long> sequencias = new HashMap<>();
        porLote.properties().forEach(par -> sequencias.put(numeroDoLote(par.getKey()), sequencia(par.getValue())));
        return sequencias;
    }

    private static int numeroDoLote(String chave) {
        try {
            return Integer.parseInt(chave);
        } catch (NumberFormatException e) {
            throw invalida();
        }
    }

    private static int lote(JsonNode mensagem) {
        JsonNode lote = mensagem.path("lote");
        if (!lote.isInt() || lote.intValue() < 1) {
            throw invalida();
        }
        return lote.intValue();
    }

    private static long sequencia(JsonNode valor) {
        if (!valor.isIntegralNumber() || !valor.canConvertToLong() || valor.longValue() < 0) {
            throw invalida();
        }
        return valor.longValue();
    }

    private static String texto(JsonNode pai, String campo, Pattern formato) {
        JsonNode valor = pai.path(campo);
        if (!valor.isTextual() || !formato.matcher(valor.textValue()).matches()) {
            throw invalida();
        }
        return valor.textValue();
    }

    private JsonNode interpretar(String texto) {
        try {
            return json.readTree(texto);
        } catch (JsonProcessingException e) {
            throw invalida();
        }
    }

    private static ErroDePregao invalida() {
        return new ErroDePregao(CodigoErro.MENSAGEM_INVALIDA);
    }
}
