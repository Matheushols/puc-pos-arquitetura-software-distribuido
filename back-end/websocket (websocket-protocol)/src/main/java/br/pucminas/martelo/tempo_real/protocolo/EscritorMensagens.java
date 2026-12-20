package br.pucminas.martelo.tempo_real.protocolo;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.stereotype.Component;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;

import br.pucminas.martelo.aplicacao.EventoPublicado;
import br.pucminas.martelo.dominio.CodigoErro;
import br.pucminas.martelo.dominio.EventoLote;
import br.pucminas.martelo.dominio.Lote;
import br.pucminas.martelo.dominio.ResultadoLance;
import br.pucminas.martelo.dominio.TipoEvento;

/** Section 8.3: what the server says, already as text. */
@Component
public class EscritorMensagens {

    private final ObjectMapper json;

    EscritorMensagens(ObjectMapper json) {
        this.json = json;
    }

    /** One event written once for everybody, and once more for the buyer it belongs to. */
    public record Aviso(String leilao, int lote, long seq, String publico, UUID destinatario,
                        List<String> doDestinatario) {

        public List<String> para(UUID usuarioId) {
            return usuarioId.equals(destinatario) ? doDestinatario : List.of(publico);
        }
    }

    public Aviso aviso(EventoPublicado publicado, boolean recuperado) {
        EventoLote evento = publicado.evento();
        Map<String, Object> dados = new LinkedHashMap<>(evento.dados());
        if (recuperado) {
            dados.put("recuperado", true);
        }
        String publico = escreverEvento(publicado, dados);
        EventoLote.Reservado reservado = evento.reservado();
        return new Aviso(publicado.leilao(), publicado.lote(), evento.sequencia(), publico,
                reservado == null ? null : reservado.usuarioId(),
                reservado == null ? List.of() : doDestinatario(publicado, dados, publico));
    }

    /** The bidder recognizes the bid by its idCliente. The winner gets the bill in a message of its own. */
    private List<String> doDestinatario(EventoPublicado publicado, Map<String, Object> dados, String publico) {
        Map<String, Object> reservados = publicado.evento().reservado().dados();
        if (publicado.evento().tipo() == TipoEvento.LOTE_ENCERRADO) {
            return List.of(publico,
                    escrever(new Envelope("ARREMATE", publicado.leilao(), publicado.lote(), null, reservados)));
        }
        Map<String, Object> completos = new LinkedHashMap<>(dados);
        completos.putAll(reservados);
        return List.of(escreverEvento(publicado, completos));
    }

    private String escreverEvento(EventoPublicado publicado, Map<String, Object> dados) {
        EventoLote evento = publicado.evento();
        return escrever(new Envelope(evento.tipo().name(), publicado.leilao(), publicado.lote(),
                evento.sequencia(), dados));
    }

    public String bemVindo(Instant horaServidor, long intervaloPingS) {
        Map<String, Object> dados = new LinkedHashMap<>();
        dados.put("horaServidor", horaServidor);
        dados.put("versaoProtocolo", Protocolo.VERSAO);
        dados.put("intervaloPingS", intervaloPingS);
        return escrever(new Envelope("BEM_VINDO", null, null, null, dados));
    }

    public String estado(Lote lote) {
        var estado = lote.estado();
        Map<String, Object> dados = new LinkedHashMap<>();
        dados.put("status", estado.status());
        dados.put("descricao", lote.cadastro().descricao());
        dados.put("quantidadeCabecas", lote.cadastro().quantidadeCabecas());
        dados.put("lanceInicial", lote.cadastro().lanceInicial());
        dados.put("incremento", lote.cadastro().incremento());
        dados.put("valor", estado.valorAtual());
        dados.put("lider", estado.lider() == null ? null : estado.lider().apelido());
        dados.put("proximoValido", lote.proximoValido());
        dados.put("fimPrevisto", estado.fimPrevisto());
        dados.put("restanteMs", estado.restante() == null ? null : estado.restante().toMillis());
        return escrever(new Envelope("ESTADO_LOTE", lote.leilao().codigo(), lote.cadastro().numero(),
                estado.sequencia(), dados));
    }

    public String recusado(String leilao, int lote, String idCliente, ResultadoLance.Recusado recusa) {
        Map<String, Object> dados = new LinkedHashMap<>();
        dados.put("idCliente", idCliente);
        dados.put("motivo", recusa.motivo());
        dados.put("valorAtual", recusa.valorAtual());
        dados.put("proximoValido", recusa.proximoValido());
        return escrever(new Envelope("LANCE_RECUSADO", leilao, lote, null, dados));
    }

    public String presenca(String leilao, long conectados) {
        return escrever(new Envelope("PRESENCA", leilao, null, null, Map.of("conectados", conectados)));
    }

    public String erro(CodigoErro codigo) {
        Map<String, Object> dados = new LinkedHashMap<>();
        dados.put("codigo", codigo.name());
        dados.put("mensagem", codigo.mensagem());
        return escrever(new Envelope("ERRO", null, null, null, dados));
    }

    private String escrever(Envelope envelope) {
        try {
            return json.writeValueAsString(envelope);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("mensagem que não vira JSON", e);
        }
    }
}
