package br.pucminas.largada.plataforma.eventos;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.nats.client.Connection;
import io.nats.client.ConsumerContext;
import io.nats.client.FetchConsumeOptions;
import io.nats.client.FetchConsumer;
import io.nats.client.JetStream;
import io.nats.client.JetStreamApiException;
import io.nats.client.JetStreamManagement;
import io.nats.client.Message;
import io.nats.client.PublishOptions;
import io.nats.client.api.AckPolicy;
import io.nats.client.api.ConsumerConfiguration;
import io.nats.client.api.DeliverPolicy;
import io.nats.client.api.PublishAck;
import io.nats.client.api.StorageType;
import io.nats.client.api.StreamConfiguration;
import io.nats.client.impl.Headers;
import io.nats.client.impl.NatsMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.Consumer;

/**
 * NATS JetStream as the paved road sees it. A publication returns only after the stream stored the message, so a
 * service can publish inside its transaction and fail the request when the message did not get there.
 */
public class Eventos implements AutoCloseable {

    /** Facts between services: kept, because a service that arrives later reads them from the start. */
    public static final String FLUXO_EVENTOS = "EVENTOS";
    /** Readings of the timing mats: many, short-lived. */
    public static final String FLUXO_LEITURAS = "LEITURAS";

    private static final Logger LOG = LoggerFactory.getLogger(Eventos.class);
    private static final Duration ESPERA_DO_ACK = Duration.ofSeconds(5);
    private static final Duration NOVA_TENTATIVA = Duration.ofSeconds(5);

    private final Connection conexao;
    private final JetStream jetStream;
    private final JetStreamManagement gestao;
    private final ObjectMapper json;
    private final Rastro rastro;
    private final List<Thread> consumidores = new CopyOnWriteArrayList<>();
    private volatile boolean ativo = true;

    public Eventos(Connection conexao, ObjectMapper json, Rastro rastro) throws IOException {
        this.conexao = conexao;
        this.jetStream = conexao.jetStream();
        this.gestao = conexao.jetStreamManagement();
        this.json = json;
        this.rastro = rastro;
        garantirFluxo(FLUXO_EVENTOS, "eventos.>", Duration.ZERO);
        garantirFluxo(FLUXO_LEITURAS, "leituras.>", Duration.ofDays(7));
    }

    /** Creates the stream or keeps it as it is: every replica of every service can call it. */
    private void garantirFluxo(String nome, String assuntos, Duration idadeMaxima) throws IOException {
        StreamConfiguration configuracao = StreamConfiguration.builder()
                .name(nome)
                .subjects(assuntos)
                .storageType(StorageType.File)
                .maxAge(idadeMaxima)
                .duplicateWindow(Duration.ofMinutes(2))
                .build();
        try {
            gestao.addStream(configuracao);
        } catch (JetStreamApiException jaExiste) {
            LOG.debug("Fluxo {} ja existe", nome);
        }
    }

    /** A durable consumer, also created by whoever needs it to exist before the reader starts (section 12.4). */
    public void garantirConsumidor(String fluxo, String duravel, String filtro, int emVoo) {
        ConsumerConfiguration configuracao = ConsumerConfiguration.builder()
                .durable(duravel)
                .filterSubject(filtro)
                .ackPolicy(AckPolicy.Explicit)
                .ackWait(Duration.ofSeconds(30))
                .maxAckPending(emVoo)
                .deliverPolicy(DeliverPolicy.All)
                .build();
        try {
            gestao.addOrUpdateConsumer(fluxo, configuracao);
        } catch (IOException | JetStreamApiException erro) {
            throw new IllegalStateException("Consumidor " + duravel + " nao criado em " + fluxo, erro);
        }
    }

    public void publicar(String assunto, String id, Object dados) {
        try {
            PublishAck ack = jetStream.publish(mensagem(assunto, dados), PublishOptions.builder().messageId(id).build());
            if (ack.hasError()) {
                throw new EventoNaoPublicadoException(assunto, new IllegalStateException(ack.getError()));
            }
        } catch (IOException | JetStreamApiException erro) {
            throw new EventoNaoPublicadoException(assunto, erro);
        }
    }

    public record Envio(String assunto, String id, Object dados) {
    }

    /** Many messages in flight at once, and only then the wait for all the confirmations. */
    public void publicarTodos(List<Envio> envios) {
        List<CompletableFuture<PublishAck>> confirmacoes = new ArrayList<>(envios.size());
        for (Envio envio : envios) {
            confirmacoes.add(jetStream.publishAsync(mensagem(envio.assunto(), envio.dados()),
                    PublishOptions.builder().messageId(envio.id()).build()));
        }
        try {
            CompletableFuture.allOf(confirmacoes.toArray(CompletableFuture[]::new))
                    .get(ESPERA_DO_ACK.toMillis(), TimeUnit.MILLISECONDS);
        } catch (InterruptedException erro) {
            Thread.currentThread().interrupt();
            throw new EventoNaoPublicadoException("lote", erro);
        } catch (ExecutionException | TimeoutException erro) {
            throw new EventoNaoPublicadoException("lote", erro);
        }
    }

    private NatsMessage mensagem(String assunto, Object dados) {
        Headers cabecalhos = new Headers();
        rastro.injetar(cabecalhos::put);
        try {
            return NatsMessage.builder().subject(assunto).headers(cabecalhos).data(json.writeValueAsBytes(dados)).build();
        } catch (JsonProcessingException erro) {
            throw new UncheckedIOException(erro);
        }
    }

    /** Each message on its own: acknowledged when the handler returns, delivered again later when it throws. */
    public void assinar(String fluxo, String duravel, String filtro, Consumer<Mensagem> tratador) {
        assinarEmLotes(fluxo, duravel, filtro, 1, lote -> tratador.accept(lote.getFirst()));
    }

    /** A batch is processed and acknowledged as a whole, which lets the handler use one transaction for it. */
    public void assinarEmLotes(String fluxo, String duravel, String filtro, int tamanho, Consumer<List<Mensagem>> tratador) {
        garantirConsumidor(fluxo, duravel, filtro, Math.max(tamanho * 4, 64));
        Thread leitor = Thread.ofVirtual().name("consumidor-" + duravel).start(() -> ler(fluxo, duravel, tamanho, tratador));
        consumidores.add(leitor);
    }

    private void ler(String fluxo, String duravel, int tamanho, Consumer<List<Mensagem>> tratador) {
        FetchConsumeOptions opcoes = FetchConsumeOptions.builder().maxMessages(tamanho).expiresIn(1000).build();
        while (ativo) {
            try {
                ConsumerContext contexto = conexao.getConsumerContext(fluxo, duravel);
                while (ativo) {
                    List<Message> lote = buscar(contexto, opcoes);
                    if (!lote.isEmpty()) {
                        tratar(duravel, lote, tratador);
                    }
                }
            } catch (InterruptedException interrompido) {
                Thread.currentThread().interrupt();
                return;
            } catch (Exception erro) {
                LOG.warn("Consumidor {} sem conexao com o NATS; nova tentativa em 1 s", duravel, erro);
                dormir();
            }
        }
    }

    private static List<Message> buscar(ConsumerContext contexto, FetchConsumeOptions opcoes) throws Exception {
        List<Message> lote = new ArrayList<>();
        try (FetchConsumer busca = contexto.fetch(opcoes)) {
            for (Message mensagem = busca.nextMessage(); mensagem != null; mensagem = busca.nextMessage()) {
                lote.add(mensagem);
            }
        }
        return lote;
    }

    private void tratar(String duravel, List<Message> lote, Consumer<List<Mensagem>> tratador) {
        Message primeira = lote.getFirst();
        try {
            rastro.continuar(duravel, nome -> cabecalho(primeira, nome), () -> tratador.accept(converter(lote)));
            lote.forEach(Message::ack);
        } catch (RuntimeException erro) {
            LOG.error("Consumidor {} falhou em {} mensagem(ns) de {}; nova entrega em {} s", duravel, lote.size(),
                    primeira.getSubject(), NOVA_TENTATIVA.toSeconds(), erro);
            lote.forEach(mensagem -> mensagem.nakWithDelay(NOVA_TENTATIVA));
        }
    }

    private List<Mensagem> converter(List<Message> lote) {
        return lote.stream().map(m -> new Mensagem(m.getSubject(), cabecalho(m, "Nats-Msg-Id"), m.getData(),
                m.metaData().timestamp().toInstant(), (int) m.metaData().deliveredCount(), json)).toList();
    }

    private static String cabecalho(Message mensagem, String nome) {
        return mensagem.hasHeaders() ? mensagem.getHeaders().getFirst(nome) : null;
    }

    private void dormir() {
        try {
            Thread.sleep(1000);
        } catch (InterruptedException interrompido) {
            Thread.currentThread().interrupt();
        }
    }

    @Override
    public void close() throws InterruptedException {
        ativo = false;
        for (Thread consumidor : consumidores) {
            consumidor.join(Duration.ofSeconds(5));
        }
    }
}
