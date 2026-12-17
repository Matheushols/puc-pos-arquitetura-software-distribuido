package br.pucminas.rotaviva.monitoramento.avaliacao;

import java.text.NumberFormat;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.pucminas.rotaviva.monitoramento.PropriedadesMonitoramento;
import br.pucminas.rotaviva.monitoramento.persistencia.AlertaRepository;
import br.pucminas.rotaviva.monitoramento.persistencia.AlertaRepository.NovoRegistro;
import br.pucminas.rotaviva.monitoramento.persistencia.AvaliacaoRepository;
import br.pucminas.rotaviva.monitoramento.persistencia.AvaliacaoVeiculo;
import br.pucminas.rotaviva.monitoramento.persistencia.CercaRepository;
import br.pucminas.rotaviva.monitoramento.persistencia.CercaRepository.AreaAtiva;
import br.pucminas.rotaviva.monitoramento.persistencia.JornadaRepository;
import br.pucminas.rotaviva.monitoramento.regras.AvaliadorDesvio;
import br.pucminas.rotaviva.monitoramento.regras.CalculadoraJornada;
import br.pucminas.rotaviva.monitoramento.regras.EstadoDesvio;
import br.pucminas.rotaviva.monitoramento.regras.TransicoesDeArea;
import br.pucminas.rotaviva.monitoramento.v1.Alerta;
import br.pucminas.rotaviva.monitoramento.v1.Severidade;
import br.pucminas.rotaviva.monitoramento.v1.TipoAlerta;
import br.pucminas.rotaviva.monitoramento.v1.TipoArea;
import br.pucminas.rotaviva.telemetria.v1.Posicao;

/**
 * RF07: evaluates each position of the fleet stream against the fences and the driving time, in one
 * transaction with the vehicle's state and the stream cursor, so a restart neither repeats nor skips work.
 */
@Service
public class ProcessadorDePosicoes {

    private static final Logger log = LoggerFactory.getLogger(ProcessadorDePosicoes.class);
    private static final List<TipoAlerta> ALERTAS_DE_JORNADA = List.of(TipoAlerta.AVISO_JORNADA, TipoAlerta.LIMITE_JORNADA);

    private final CercaRepository cercas;
    private final AlertaRepository alertas;
    private final JornadaRepository jornadas;
    private final AvaliacaoRepository avaliacoes;
    private final DistribuidorAlertas distribuidor;
    private final AvaliadorDesvio avaliadorDesvio;
    private final CalculadoraJornada calculadoraJornada;
    private final PropriedadesMonitoramento propriedades;
    private final ZoneId fuso;
    private final Clock relogio;

    public ProcessadorDePosicoes(CercaRepository cercas, AlertaRepository alertas, JornadaRepository jornadas,
            AvaliacaoRepository avaliacoes, DistribuidorAlertas distribuidor, PropriedadesMonitoramento propriedades,
            Clock relogio) {
        this.cercas = cercas;
        this.alertas = alertas;
        this.jornadas = jornadas;
        this.avaliacoes = avaliacoes;
        this.distribuidor = distribuidor;
        this.avaliadorDesvio = new AvaliadorDesvio(propriedades.confirmacoesDesvio());
        this.calculadoraJornada = new CalculadoraJornada(propriedades.jornada().regra());
        this.propriedades = propriedades;
        this.fuso = ZoneId.of(propriedades.jornada().fuso());
        this.relogio = relogio;
    }

    /**
     * @param motoristaId driver of the vehicle, zero when unknown (then the driving time is not counted)
     */
    @Transactional
    public void processar(Posicao posicao, long motoristaId) {
        avaliacoes.avancarCursor(posicao.getRecebidaMs());
        int veiculo = posicao.getVeiculoId();
        Instant instante = Instant.ofEpochMilli(posicao.getInstanteMs());
        AvaliacaoVeiculo anterior = avaliacoes.de(veiculo);
        if (!instante.isAfter(anterior.ultimoInstante())) {
            // Already evaluated: the resumed stream repeats what was live (section 8.2).
            return;
        }
        if (Duration.between(instante, relogio.instant()).compareTo(propriedades.atrasoMaximoAlertas()) > 0) {
            // RN04: stored in the history by Ingestao, but no real-time alert.
            avaliacoes.salvar(veiculo, new AvaliacaoVeiculo(instante, posicao.getIgnicao(), anterior.desvio(),
                    anterior.areasDentro()));
            return;
        }
        EstadoDesvio desvio = avaliarCorredor(posicao, instante, anterior.desvio());
        Set<UUID> areas = avaliarAreas(posicao, instante, anterior.areasDentro());
        if (motoristaId > 0) {
            avaliarJornada(posicao, instante, motoristaId);
        }
        avaliacoes.salvar(veiculo, new AvaliacaoVeiculo(instante, posicao.getIgnicao(), desvio, areas));
    }

    private EstadoDesvio avaliarCorredor(Posicao posicao, Instant instante, EstadoDesvio anterior) {
        var distancia = cercas.distanciaAoCorredor(posicao.getVeiculoId(), posicao.getLatitudeE6(),
                posicao.getLongitudeE6());
        if (distancia.isEmpty()) {
            return EstadoDesvio.DENTRO;
        }
        var avaliacao = avaliadorDesvio.avaliar(anterior, distancia.get().distanciaM(), distancia.get().metadeLarguraM());
        switch (avaliacao.acao()) {
            case ALERTAR -> abrir(new NovoRegistro(posicao.getVeiculoId(), null, TipoAlerta.DESVIO_DE_ROTA,
                    Severidade.ATENCAO, instante,
                    "Desvio de rota: " + metros(distancia.get().distanciaM()) + " da rota planejada, "
                            + propriedades.confirmacoesDesvio() + " posicoes seguidas fora do corredor",
                    0));
            case RESOLVER -> resolver(alertas.resolver(posicao.getVeiculoId(), List.of(TipoAlerta.DESVIO_DE_ROTA),
                    instante));
            case NENHUMA -> {
            }
        }
        return avaliacao.estado();
    }

    private Set<UUID> avaliarAreas(Posicao posicao, Instant instante, Set<UUID> antes) {
        Map<UUID, AreaAtiva> agora = cercas.areasQueContem(posicao.getLatitudeE6(), posicao.getLongitudeE6());
        TransicoesDeArea transicoes = TransicoesDeArea.entre(antes, agora.keySet());
        for (UUID entrou : transicoes.entradas()) {
            AreaAtiva area = agora.get(entrou);
            if (area.tipo() == TipoArea.RISCO) {
                abrir(new NovoRegistro(posicao.getVeiculoId(), entrou, TipoAlerta.ENTRADA_AREA_RISCO,
                        Severidade.CRITICA, instante, "Entrada em area de risco: " + area.nome(), 0));
            } else {
                cercas.registrarPassagem(posicao.getVeiculoId(), entrou, "CHEGADA", instante);
            }
        }
        for (UUID saiu : transicoes.saidas()) {
            cercas.area(saiu).ifPresent(area -> {
                if (area.tipo() == TipoArea.RISCO) {
                    resolver(alertas.resolverDaArea(posicao.getVeiculoId(), saiu, instante));
                } else {
                    cercas.registrarPassagem(posicao.getVeiculoId(), saiu, "SAIDA", instante);
                }
            });
        }
        return new HashSet<>(agora.keySet());
    }

    private void avaliarJornada(Posicao posicao, Instant instante, long motoristaId) {
        var resultado = calculadoraJornada.registrar(jornadas.estado(motoristaId), instante,
                posicao.getVelocidadeKmh());
        jornadas.salvar(motoristaId, resultado.estado());
        LocalDate dia = LocalDate.ofInstant(instante, fuso);
        jornadas.somarAoDia(motoristaId, dia, resultado.direcao(), resultado.parado(),
                resultado.estado().direcaoContinua(), relogio.instant());
        for (CalculadoraJornada.Evento evento : resultado.eventos()) {
            switch (evento.tipo()) {
                case AVISO -> abrir(new NovoRegistro(posicao.getVeiculoId(), null, TipoAlerta.AVISO_JORNADA,
                        Severidade.ATENCAO, instante, "Faltam " + evento.restante().toMinutes()
                                + " minutos para o limite de direcao continua do motorista " + motoristaId,
                        evento.restante().toSeconds()));
                case LIMITE -> abrir(new NovoRegistro(posicao.getVeiculoId(), null, TipoAlerta.LIMITE_JORNADA,
                        Severidade.CRITICA, instante,
                        "Limite de direcao continua atingido pelo motorista " + motoristaId, 0));
                case PAUSA_CUMPRIDA -> resolver(alertas.resolver(posicao.getVeiculoId(), ALERTAS_DE_JORNADA, instante));
            }
        }
    }

    private void abrir(NovoRegistro novo) {
        Alerta alerta = alertas.inserir(novo);
        log.info("alerta {} do veiculo {}: {}", alerta.getTipo(), alerta.getVeiculoId(), alerta.getDescricao());
        distribuidor.publicarDepoisDoCommit(alerta);
    }

    private void resolver(List<Alerta> resolvidos) {
        resolvidos.forEach(distribuidor::publicarDepoisDoCommit);
    }

    private static String metros(double distancia) {
        return NumberFormat.getIntegerInstance(Locale.forLanguageTag("pt-BR")).format(Math.round(distancia)) + " m";
    }
}
