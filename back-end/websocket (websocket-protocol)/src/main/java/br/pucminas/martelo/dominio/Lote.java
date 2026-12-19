package br.pucminas.martelo.dominio;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** RN01 to RN13. Knows nothing about connections, the database or which instance is running it. */
public final class Lote {

    private static final int SALTO_MAXIMO = 10;
    private static final Duration PRORROGACAO = Duration.ofSeconds(30);

    private final UUID id;
    private final Leilao leilao;
    private final CadastroLote cadastro;
    private EstadoPregao estado;

    public Lote(UUID id, Leilao leilao, CadastroLote cadastro, EstadoPregao estado) {
        this.id = id;
        this.leilao = leilao;
        this.cadastro = cadastro;
        this.estado = estado;
    }

    public EventoLote abrir(Instant agora) {
        exigir(StatusLote.AGUARDANDO);
        estado = estado.abrir(agora.plus(cadastro.duracao()));
        Map<String, Object> dados = new LinkedHashMap<>();
        dados.put("descricao", cadastro.descricao());
        dados.put("quantidadeCabecas", cadastro.quantidadeCabecas());
        dados.put("lanceInicial", cadastro.lanceInicial());
        dados.put("incremento", cadastro.incremento());
        dados.put("fimPrevisto", estado.fimPrevisto());
        return evento(TipoEvento.LOTE_ABERTO, agora, dados, null);
    }

    /** Validates and, when the bid is good, applies it: new value, new leader and maybe a new end. */
    public ResultadoLance receber(Lance lance, Habilitacao habilitacao, Instant agora) {
        Optional<MotivoRecusa> recusa = validarLance(lance, habilitacao, agora);
        if (recusa.isPresent()) {
            return recusar(recusa.get());
        }
        return new ResultadoLance.Aceito(aplicarLance(lance, agora));
    }

    public ResultadoLance.Recusado recusar(MotivoRecusa motivo) {
        return new ResultadoLance.Recusado(motivo, estado.valorAtual(), proximoValido());
    }

    private Optional<MotivoRecusa> validarLance(Lance lance, Habilitacao habilitacao, Instant agora) {
        return recusaPelaSituacao(agora)
                .or(() -> recusaPeloValor(lance))
                .or(() -> recusaPeloLimite(lance, habilitacao));
    }

    private Optional<MotivoRecusa> recusaPelaSituacao(Instant agora) {
        return switch (estado.status()) {
            case AGUARDANDO -> Optional.of(MotivoRecusa.LOTE_NAO_ABERTO);
            case PAUSADO -> Optional.of(MotivoRecusa.LOTE_PAUSADO);
            case ARREMATADO, SEM_ARREMATE -> Optional.of(MotivoRecusa.LOTE_ENCERRADO);
            case ABERTO -> vencido(agora) ? Optional.of(MotivoRecusa.LOTE_ENCERRADO) : Optional.empty();
        };
    }

    private Optional<MotivoRecusa> recusaPeloValor(Lance lance) {
        BigDecimal valor = lance.valorPorCabeca();
        if (lidera(lance.comprador())) {
            return Optional.of(MotivoRecusa.JA_E_O_LIDER);
        }
        if (valor.compareTo(cadastro.lanceInicial()) < 0 || !alinhadoAoIncremento(valor)) {
            return Optional.of(MotivoRecusa.VALOR_INVALIDO);
        }
        if (valor.compareTo(proximoValido()) < 0) {
            return Optional.of(MotivoRecusa.LANCE_DESATUALIZADO);
        }
        return valor.compareTo(maiorValido()) > 0 ? Optional.of(MotivoRecusa.SALTO_EXCESSIVO) : Optional.empty();
    }

    private Optional<MotivoRecusa> recusaPeloLimite(Lance lance, Habilitacao habilitacao) {
        Arremate seVencer = arrematePara(lance.comprador(), lance.valorPorCabeca());
        return habilitacao.comporta(seVencer) ? Optional.empty() : Optional.of(MotivoRecusa.LIMITE_DE_CREDITO);
    }

    private EventoLote aplicarLance(Lance lance, Instant agora) {
        Instant fim = prorrogarSeNecessario(agora);
        boolean prorrogado = !fim.equals(estado.fimPrevisto());
        estado = estado.comLance(lance.valorPorCabeca(), lance.comprador(), fim);
        Map<String, Object> dados = new LinkedHashMap<>();
        dados.put("valor", lance.valorPorCabeca());
        dados.put("comprador", lance.comprador().apelido());
        dados.put("fimPrevisto", fim);
        dados.put("prorrogado", prorrogado);
        return evento(TipoEvento.LANCE_ACEITO, agora, dados,
                new EventoLote.Reservado(lance.comprador().usuarioId(), Map.of("idCliente", lance.idCliente())));
    }

    /** RN08: a bid in the last 30 seconds leaves 30 seconds for an answer. */
    private Instant prorrogarSeNecessario(Instant agora) {
        Instant minimo = agora.plus(PRORROGACAO);
        return estado.fimPrevisto().isBefore(minimo) ? minimo : estado.fimPrevisto();
    }

    public EventoLote pausar(Instant agora) {
        exigir(StatusLote.ABERTO);
        if (vencido(agora)) {
            throw new ErroDePregao(CodigoErro.ESTADO_INVALIDO);
        }
        estado = estado.pausar(Duration.between(agora, estado.fimPrevisto()));
        Map<String, Object> dados = new LinkedHashMap<>();
        dados.put("restanteMs", estado.restante().toMillis());
        return evento(TipoEvento.LOTE_PAUSADO, agora, dados, null);
    }

    /** RN10: comes back with the time that was left, never less than 30 seconds. */
    public EventoLote retomar(Instant agora) {
        exigir(StatusLote.PAUSADO);
        Duration falta = estado.restante().compareTo(PRORROGACAO) < 0 ? PRORROGACAO : estado.restante();
        estado = estado.retomar(agora.plus(falta));
        Map<String, Object> dados = new LinkedHashMap<>();
        dados.put("restanteMs", falta.toMillis());
        dados.put("fimPrevisto", estado.fimPrevisto());
        return evento(TipoEvento.LOTE_RETOMADO, agora, dados, null);
    }

    public boolean vencido(Instant agora) {
        return estado.status() == StatusLote.ABERTO && !agora.isBefore(estado.fimPrevisto());
    }

    /** RN11. {@code doLider} is the approval of the current leader, or null when nobody bid. */
    public Encerramento encerrar(Instant agora, Habilitacao doLider) {
        exigir(StatusLote.ABERTO);
        return estado.lider() == null ? semArremate(agora) : arrematar(agora, doLider);
    }

    private Encerramento semArremate(Instant agora) {
        estado = estado.encerrar(StatusLote.SEM_ARREMATE);
        Map<String, Object> dados = new LinkedHashMap<>();
        dados.put("resultado", StatusLote.SEM_ARREMATE.name());
        return new Encerramento(evento(TipoEvento.LOTE_ENCERRADO, agora, dados, null), Optional.empty());
    }

    private Encerramento arrematar(Instant agora, Habilitacao doLider) {
        Participante vencedor = estado.lider();
        Arremate arremate = arrematePara(vencedor, estado.valorAtual());
        estado = estado.encerrar(StatusLote.ARREMATADO);
        Map<String, Object> dados = new LinkedHashMap<>();
        dados.put("resultado", StatusLote.ARREMATADO.name());
        dados.put("vencedor", vencedor.apelido());
        dados.put("valorPorCabeca", arremate.valorPorCabeca());
        dados.put("totalLote", arremate.totalLote());
        EventoLote evento = evento(TipoEvento.LOTE_ENCERRADO, agora, dados,
                new EventoLote.Reservado(vencedor.usuarioId(), contaDoVencedor(arremate, doLider)));
        return new Encerramento(evento, Optional.of(arremate));
    }

    private static Map<String, Object> contaDoVencedor(Arremate arremate, Habilitacao doLider) {
        Map<String, Object> dados = new LinkedHashMap<>();
        dados.put("valorPorCabeca", arremate.valorPorCabeca());
        dados.put("totalLote", arremate.totalLote());
        dados.put("comissao", arremate.comissao());
        dados.put("totalComprador", arremate.totalComprador());
        dados.put("limiteDisponivel", doLider.comprometer(arremate).disponivel());
        return dados;
    }

    public void repassar() {
        exigir(StatusLote.SEM_ARREMATE);
        estado = estado.repassar();
    }

    /** RN02: the opening bid may be the starting price itself; after that, at least one increment more. */
    public BigDecimal proximoValido() {
        return estado.valorAtual() == null
                ? cadastro.lanceInicial()
                : estado.valorAtual().add(cadastro.incremento());
    }

    /** RN03. */
    private BigDecimal maiorValido() {
        BigDecimal base = estado.valorAtual() == null ? cadastro.lanceInicial() : estado.valorAtual();
        return base.add(cadastro.incremento().multiply(BigDecimal.valueOf(SALTO_MAXIMO)));
    }

    private boolean alinhadoAoIncremento(BigDecimal valor) {
        return valor.subtract(cadastro.lanceInicial()).remainder(cadastro.incremento()).signum() == 0;
    }

    private boolean lidera(Participante comprador) {
        return estado.lider() != null && estado.lider().compradorId().equals(comprador.compradorId());
    }

    private Arremate arrematePara(Participante comprador, BigDecimal valor) {
        return Arremate.calcular(comprador.compradorId(), valor, cadastro.quantidadeCabecas(),
                leilao.comissaoPercentual());
    }

    private EventoLote evento(TipoEvento tipo, Instant agora, Map<String, Object> dados,
                              EventoLote.Reservado reservado) {
        dados.put("instante", agora);
        return new EventoLote(estado.sequencia(), tipo, agora, dados, reservado);
    }

    private void exigir(StatusLote esperado) {
        if (estado.status() != esperado) {
            throw new ErroDePregao(CodigoErro.ESTADO_INVALIDO);
        }
    }

    public UUID id() {
        return id;
    }

    public Leilao leilao() {
        return leilao;
    }

    public CadastroLote cadastro() {
        return cadastro;
    }

    public EstadoPregao estado() {
        return estado;
    }
}
