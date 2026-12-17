package br.pucminas.rotaviva.ingestao.grpc;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import br.pucminas.rotaviva.ingestao.PropriedadesIngestao;
import br.pucminas.rotaviva.ingestao.fluxo.DistribuidorPosicoes;
import br.pucminas.rotaviva.ingestao.persistencia.PosicaoRepository;
import br.pucminas.rotaviva.ingestao.persistencia.Veiculo;
import br.pucminas.rotaviva.ingestao.persistencia.VeiculoRepository;
import br.pucminas.rotaviva.ingestao.regras.LimiteDeRitmo;
import br.pucminas.rotaviva.ingestao.regras.ValidacaoDePosicao;
import br.pucminas.rotaviva.plataforma.erros.ErroRpc;
import br.pucminas.rotaviva.plataforma.fluxo.FluxoDoAssinante;
import br.pucminas.rotaviva.plataforma.seguranca.Chamador;
import br.pucminas.rotaviva.plataforma.seguranca.Papel;
import br.pucminas.rotaviva.telemetria.v1.EstadoVeiculo;
import br.pucminas.rotaviva.telemetria.v1.PedidoAcompanhamento;
import br.pucminas.rotaviva.telemetria.v1.PedidoFrota;
import br.pucminas.rotaviva.telemetria.v1.PedidoTrajeto;
import br.pucminas.rotaviva.telemetria.v1.PedidoVeiculo;
import br.pucminas.rotaviva.telemetria.v1.Posicao;
import br.pucminas.rotaviva.telemetria.v1.ResumoEnvio;
import br.pucminas.rotaviva.telemetria.v1.TelemetriaGrpc;
import br.pucminas.rotaviva.telemetria.v1.Trajeto;
import io.grpc.stub.StreamObserver;

/** The four kinds of call of the Telemetria contract (section 7). */
@Component
public class TelemetriaServico extends TelemetriaGrpc.TelemetriaImplBase {

    private static final Logger log = LoggerFactory.getLogger(TelemetriaServico.class);
    private static final int MAXIMO_DE_PONTOS_NO_TRAJETO = 10_000;
    private static final int LIMITE_ACOMPANHAR_VEICULO = 1_000;

    private final PosicaoRepository posicoes;
    private final VeiculoRepository veiculos;
    private final DistribuidorPosicoes distribuidor;
    private final ValidacaoDePosicao validacao;
    private final LimiteDeRitmo ritmo;
    private final Clock relogio;
    private final PropriedadesIngestao propriedades;

    public TelemetriaServico(PosicaoRepository posicoes, VeiculoRepository veiculos,
            DistribuidorPosicoes distribuidor, PropriedadesIngestao propriedades, Clock relogio) {
        this.posicoes = posicoes;
        this.veiculos = veiculos;
        this.distribuidor = distribuidor;
        this.validacao = new ValidacaoDePosicao(propriedades.toleranciaNoFuturo());
        this.ritmo = new LimiteDeRitmo(propriedades.mensagensPorSegundo(), propriedades.rajadaMaxima(), relogio);
        this.relogio = relogio;
        this.propriedades = propriedades;
    }

    /** Client streaming (RF01, RF02): the summary goes back when the tracker half-closes. */
    @Override
    public StreamObserver<Posicao> enviarPosicoes(StreamObserver<ResumoEnvio> resposta) {
        Chamador chamador = Chamador.atual();
        Integer veiculoDoRastreador = veiculoQueORastreadorPodeEnviar(chamador);
        return new RecebimentoDePosicoes(veiculoDoRastreador, resposta);
    }

    /** Server streaming (RF03): the last known position, then every new one. */
    @Override
    public void acompanharVeiculo(PedidoAcompanhamento pedido, StreamObserver<Posicao> saida) {
        Veiculo veiculo = veiculoQueOChamadorPodeLer(pedido.getVeiculoId());
        FluxoDoAssinante<Posicao> fluxo = new FluxoDoAssinante<>(saida, LIMITE_ACOMPANHAR_VEICULO);
        posicoes.ultima(veiculo.id()).ifPresent(fluxo::enviar);
        distribuidor.acompanharVeiculo(veiculo.id(), fluxo);
    }

    /** Server streaming (RF04), internal only, resuming from desde_ms (section 8.2). */
    @Override
    public void acompanharFrota(PedidoFrota pedido, StreamObserver<Posicao> saida) {
        Chamador.atual().exigirInterno();
        FluxoDoAssinante<Posicao> fluxo = new FluxoDoAssinante<>(saida, propriedades.limiteAssinante());
        distribuidor.acompanharFrota(fluxo, destino -> {
            if (pedido.getDesdeMs() > 0) {
                posicoes.recebidasDesde(Instant.ofEpochMilli(pedido.getDesdeMs()), destino);
            }
        });
        log.info("fluxo da frota aberto para {} desde {}", Chamador.atual().nome(), pedido.getDesdeMs());
    }

    /** Unary (RF05). */
    @Override
    public void consultarVeiculo(PedidoVeiculo pedido, StreamObserver<EstadoVeiculo> resposta) {
        Veiculo veiculo = veiculoQueOChamadorPodeLer(pedido.getVeiculoId());
        EstadoVeiculo.Builder estado = EstadoVeiculo.newBuilder()
                .setVeiculoId(veiculo.id())
                .setPlaca(veiculo.placa())
                .setDescricao(veiculo.descricao())
                .setMotoristaId(veiculo.motoristaAtual());
        posicoes.ultima(veiculo.id()).ifPresent(estado::setUltimaPosicao);
        resposta.onNext(estado.build());
        resposta.onCompleted();
    }

    /** Unary (RF05): one day at most, in time order. */
    @Override
    public void consultarTrajeto(PedidoTrajeto pedido, StreamObserver<Trajeto> resposta) {
        Chamador.atual().exigirPapel(Papel.OPERADOR, Papel.GESTOR);
        Veiculo veiculo = existente(pedido.getVeiculoId());
        Instant inicio = Instant.ofEpochMilli(pedido.getInicioMs());
        Instant fim = Instant.ofEpochMilli(pedido.getFimMs());
        if (!fim.isAfter(inicio)) {
            throw ErroRpc.argumentoInvalido("fim_ms", "precisa ser depois de inicio_ms");
        }
        if (Duration.between(inicio, fim).compareTo(propriedades.periodoTrajeto()) > 0) {
            throw ErroRpc.argumentoInvalido("fim_ms", "intervalo maior que " + propriedades.periodoTrajeto());
        }
        List<Posicao> pontos = posicoes.trajeto(veiculo.id(), inicio, fim, MAXIMO_DE_PONTOS_NO_TRAJETO);
        resposta.onNext(Trajeto.newBuilder().setVeiculoId(veiculo.id()).addAllPosicoes(pontos).build());
        resposta.onCompleted();
    }

    /**
     * Trackers come through the edge with their certificate: only the vehicle of that certificate (section 18).
     * Internal services are trusted. Anyone else may not send positions.
     *
     * @return the only vehicle allowed, or null when the caller is a trusted internal service
     */
    private Integer veiculoQueORastreadorPodeEnviar(Chamador chamador) {
        if (chamador.interno()) {
            return null;
        }
        String certificado = chamador.certificadoDaBorda()
                .orElseThrow(() -> ErroRpc.permissaoNegada("posicoes so com o certificado do rastreador"));
        return veiculos.porCertificado(certificado)
                .map(Veiculo::id)
                .orElseThrow(() -> ErroRpc.permissaoNegada("certificado sem veiculo cadastrado: " + certificado));
    }

    /** Operators and managers read any vehicle; a tracker reads only its own; internal services anything. */
    private Veiculo veiculoQueOChamadorPodeLer(int veiculoId) {
        Chamador chamador = Chamador.atual();
        if (chamador.interno() || chamador.tem(Papel.OPERADOR) || chamador.tem(Papel.GESTOR)) {
            return existente(veiculoId);
        }
        Optional<Veiculo> doCertificado = chamador.certificadoDaBorda().flatMap(veiculos::porCertificado);
        if (doCertificado.isEmpty()) {
            chamador.exigirPapel(Papel.OPERADOR, Papel.GESTOR);
        }
        if (doCertificado.get().id() != veiculoId) {
            throw ErroRpc.permissaoNegada("o rastreador so consulta o proprio veiculo");
        }
        return doCertificado.get();
    }

    private Veiculo existente(int veiculoId) {
        return veiculos.porId(veiculoId)
                .orElseThrow(() -> ErroRpc.naoEncontrado("veiculo " + veiculoId + " nao cadastrado"));
    }

    /** One EnviarPosicoes call: messages arrive one at a time, in order. */
    private final class RecebimentoDePosicoes implements StreamObserver<Posicao> {

        private final Integer veiculoPermitido;
        private final StreamObserver<ResumoEnvio> resposta;
        private int recebidas;
        private int aceitas;
        private int duplicadas;
        private long ultimoInstanteMs;
        private boolean encerrado;

        private RecebimentoDePosicoes(Integer veiculoPermitido, StreamObserver<ResumoEnvio> resposta) {
            this.veiculoPermitido = veiculoPermitido;
            this.resposta = resposta;
        }

        @Override
        public void onNext(Posicao posicao) {
            if (encerrado) {
                return;
            }
            try {
                receber(posicao);
            } catch (RuntimeException e) {
                encerrado = true;
                resposta.onError(ErroRpc.traduzir(e));
            }
        }

        private void receber(Posicao posicao) {
            if (veiculoPermitido != null && veiculoPermitido != posicao.getVeiculoId()) {
                // BOLA: the certificate of one vehicle sending positions of another (T05).
                log.warn("rastreador do veiculo {} enviou posicao do veiculo {}", veiculoPermitido,
                        posicao.getVeiculoId());
                throw ErroRpc.permissaoNegada("o certificado e do veiculo " + veiculoPermitido);
            }
            validacao.verificar(posicao, relogio.instant()).ifPresent(violacao -> {
                throw ErroRpc.argumentoInvalido(violacao.campo(), violacao.motivo());
            });
            existente(posicao.getVeiculoId());
            if (!ritmo.consumir(posicao.getVeiculoId())) {
                throw ErroRpc.recursoEsgotado("acima de " + propriedades.mensagensPorSegundo()
                        + " mensagens por segundo: espere e reduza o ritmo");
            }
            recebidas++;
            ultimoInstanteMs = Math.max(ultimoInstanteMs, posicao.getInstanteMs());
            Instant recebidaEm = relogio.instant();
            if (posicoes.inserir(posicao, recebidaEm)) {
                aceitas++;
                distribuidor.publicar(posicao.toBuilder().setRecebidaMs(recebidaEm.toEpochMilli()).build());
            } else {
                duplicadas++;
            }
        }

        @Override
        public void onError(Throwable erro) {
            // The tracker gave up (signal lost, cancelled): what arrived is stored; it resends the rest.
            encerrado = true;
            log.debug("envio de posicoes interrompido depois de {} recebidas: {}", recebidas, erro.toString());
        }

        @Override
        public void onCompleted() {
            if (encerrado) {
                return;
            }
            encerrado = true;
            resposta.onNext(ResumoEnvio.newBuilder()
                    .setRecebidas(recebidas)
                    .setAceitas(aceitas)
                    .setDuplicadas(duplicadas)
                    .setUltimoInstanteMs(ultimoInstanteMs)
                    .build());
            resposta.onCompleted();
        }
    }
}
