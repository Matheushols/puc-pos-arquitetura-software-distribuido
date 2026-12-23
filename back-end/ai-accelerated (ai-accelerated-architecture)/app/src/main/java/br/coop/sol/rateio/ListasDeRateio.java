package br.coop.sol.rateio;

import br.coop.sol.geracao.Usina;
import br.coop.sol.geracao.Usinas;
import br.coop.sol.plataforma.erros.RegraViolada;
import br.coop.sol.rateio.interno.ArquivoDaDistribuidora;
import br.coop.sol.rateio.interno.RepositorioDeCotas;
import br.coop.sol.rateio.interno.RepositorioDeListas;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.YearMonth;
import java.util.UUID;

/** UC03: generate the list, download it for the portal of the distributor (ADR-SOL-04) and mark it as sent. */
@Service
public class ListasDeRateio {

    private final Usinas usinas;
    private final Cotas cotas;
    private final RepositorioDeCotas repositorioDeCotas;
    private final RepositorioDeListas repositorio;
    private final ApplicationEventPublisher eventos;
    private final Clock relogio;

    ListasDeRateio(Usinas usinas, Cotas cotas, RepositorioDeCotas repositorioDeCotas, RepositorioDeListas repositorio,
                   ApplicationEventPublisher eventos, Clock relogio) {
        this.usinas = usinas;
        this.cotas = cotas;
        this.repositorioDeCotas = repositorioDeCotas;
        this.repositorio = repositorio;
        this.eventos = eventos;
        this.relogio = relogio;
    }

    /** Generates the list of the next open cycle. Until it is sent, generating again replaces it. */
    @Transactional
    public ListaDeRateio gerar(UUID usinaId) {
        repositorioDeCotas.travar(usinaId);
        ListaDeRateio lista = montar(usinas.porId(usinaId), cotas.proximoCiclo(usinaId));
        lista.validar();
        repositorio.gravar(lista, ArquivoDaDistribuidora.escrever(lista), relogio.instant());
        eventos.publishEvent(new ListaDeRateioGerada(usinaId, lista.ciclo(), lista.cotas().size()));
        return lista;
    }

    public String arquivo(UUID usinaId, YearMonth ciclo) {
        return repositorio.arquivo(usinaId, ciclo).orElseThrow(() -> naoGerada(ciclo));
    }

    @Transactional
    public void registrarEnvio(UUID usinaId, YearMonth ciclo) {
        repositorioDeCotas.travar(usinaId);
        String gerado = arquivo(usinaId, ciclo);
        if (ciclo.isBefore(cotas.proximoCiclo(usinaId))) {
            throw RegraViolada.conflito("ciclo-fechado",
                    "A lista de " + ciclo + " já foi enviada ou o ciclo já começou (RN04).");
        }
        if (!gerado.equals(ArquivoDaDistribuidora.escrever(montar(usinas.porId(usinaId), ciclo)))) {
            throw RegraViolada.conflito("lista-desatualizada",
                    "As cotas mudaram depois que a lista de " + ciclo + " foi gerada. Gere a lista de novo.");
        }
        repositorio.marcarEnviada(usinaId, ciclo, relogio.instant());
        eventos.publishEvent(new ListaDeRateioEnviada(usinaId, ciclo));
    }

    /** The content of a list that was sent. Its quotas cannot change any more. */
    public ListaDeRateio enviada(UUID usinaId, YearMonth ciclo) {
        return montar(usinas.porId(usinaId), ciclo);
    }

    private ListaDeRateio montar(Usina usina, YearMonth ciclo) {
        return new ListaDeRateio(usina.id(), usina.nome(), usina.distribuidora(), ciclo,
                repositorioDeCotas.emVigor(usina.id(), ciclo));
    }

    private static RegraViolada naoGerada(YearMonth ciclo) {
        return RegraViolada.naoEncontrada("A lista de rateio de " + ciclo + " ainda não foi gerada.");
    }
}
