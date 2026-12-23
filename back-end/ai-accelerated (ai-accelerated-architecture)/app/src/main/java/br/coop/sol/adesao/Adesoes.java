package br.coop.sol.adesao;

import br.coop.sol.adesao.interno.RepositorioDeAssinantes;
import br.coop.sol.plataforma.erros.RegraViolada;
import br.coop.sol.rateio.Cotas;
import br.coop.sol.rateio.PedidoDeCota;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** UC01, UC02, UC08 and UC09: from joining to leaving, with the waiting list in between. */
@Service
public class Adesoes {

    /** RN09. */
    private static final int DIAS_DE_AVISO = 90;

    private final RepositorioDeAssinantes repositorio;
    private final Cotas cotas;
    private final ApplicationEventPublisher eventos;
    private final Clock relogio;

    Adesoes(RepositorioDeAssinantes repositorio, Cotas cotas, ApplicationEventPublisher eventos, Clock relogio) {
        this.repositorio = repositorio;
        this.cotas = cotas;
        this.eventos = eventos;
        this.relogio = relogio;
    }

    /** The answer does not tell which of the two is taken: it would reveal who is a subscriber. */
    @Transactional
    public UUID solicitar(NovaAdesao nova, String senhaHash) {
        UUID id = UUID.randomUUID();
        if (!repositorio.incluir(id, nova, senhaHash, relogio.instant())) {
            throw RegraViolada.conflito("adesao-ja-existe", "CPF ou unidade consumidora já cadastrados.");
        }
        eventos.publishEvent(new AdesaoSolicitada(id));
        return id;
    }

    public Assinante porId(UUID id) {
        return repositorio.buscar(id).orElseThrow(() -> naoEncontrado(id));
    }

    /** Defines the quota, or puts the subscriber at the end of the waiting list when the plant is full. */
    @Transactional
    public Assinante aprovar(UUID id, UUID usinaId) {
        Assinante assinante = travado(id, StatusAssinante.SOLICITADO);
        // Whoever already waits comes first, even if a smaller quota would fit now.
        Optional<YearMonth> inicio = repositorio.filaDeEspera(usinaId).isEmpty()
                ? cotas.definir(usinaId, pedidos(assinante))
                : Optional.empty();
        inicio.ifPresentOrElse(ciclo -> registrarAprovacao(id, usinaId, ciclo), () -> {
            repositorio.colocarNaEspera(id, usinaId, relogio.instant());
            eventos.publishEvent(new AssinanteEntrouNaEspera(id, usinaId));
        });
        return porId(id);
    }

    /** RN09: 90 days of notice, then out of the next list. The room goes to the waiting list right away. */
    @Transactional
    public Assinante solicitarSaida(UUID id) {
        Assinante assinante = travado(id, StatusAssinante.ATIVO);
        LocalDate fimDoAviso = LocalDate.now(relogio).plusDays(DIAS_DE_AVISO);
        YearMonth semCota = cotas.encerrar(assinante.usinaId(),
                assinante.unidades().stream().map(Unidade::numeroUc).toList(), YearMonth.from(fimDoAviso).plusMonths(1));
        repositorio.registrarSaida(id, semCota.atDay(1));
        eventos.publishEvent(new SaidaSolicitada(id, assinante.usinaId(), semCota));
        oferecerParaEspera(assinante.usinaId(), semCota);
        return porId(id);
    }

    /** Section 18.2: the quota of an approved subscriber begins, and the one of who is leaving ends. */
    @Transactional
    public void virarCiclo() {
        repositorio.concluirTransicoes(LocalDate.now(relogio));
    }

    /** UC09, in order of arrival: it stops at the first one that does not fit, so nobody is overtaken. */
    private void oferecerParaEspera(UUID usinaId, YearMonth ciclo) {
        for (UUID id : repositorio.filaDeEspera(usinaId)) {
            if (cotas.definir(usinaId, pedidos(porId(id)), ciclo).isEmpty()) {
                return;
            }
            registrarAprovacao(id, usinaId, ciclo);
        }
    }

    private void registrarAprovacao(UUID id, UUID usinaId, YearMonth ciclo) {
        repositorio.aprovar(id, usinaId, ciclo.atDay(1));
        eventos.publishEvent(new AdesaoAprovada(id, usinaId, ciclo));
    }

    private Assinante travado(UUID id, StatusAssinante esperado) {
        if (!repositorio.travar(id)) {
            throw naoEncontrado(id);
        }
        Assinante assinante = porId(id);
        if (assinante.status() != esperado) {
            throw RegraViolada.conflito("status-invalido",
                    "O assinante está " + assinante.status() + ", e a operação exige " + esperado + ".");
        }
        return assinante;
    }

    private static List<PedidoDeCota> pedidos(Assinante assinante) {
        return assinante.unidades().stream()
                .map(unidade -> new PedidoDeCota(unidade.numeroUc(), unidade.distribuidora(),
                        unidade.consumoMedioKwh()))
                .toList();
    }

    private static RegraViolada naoEncontrado(UUID id) {
        return RegraViolada.naoEncontrada("Assinante " + id + " não encontrado.");
    }
}
