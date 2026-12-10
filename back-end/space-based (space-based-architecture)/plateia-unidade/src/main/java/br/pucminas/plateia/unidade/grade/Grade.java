package br.pucminas.plateia.unidade.grade;

import br.pucminas.plateia.modelo.ContadorSetor;
import br.pucminas.plateia.modelo.CotaCpf;
import br.pucminas.plateia.modelo.CotaShow;
import br.pucminas.plateia.modelo.Ingresso;
import br.pucminas.plateia.modelo.Lugar;
import br.pucminas.plateia.modelo.NomesGrade;
import br.pucminas.plateia.modelo.PosicaoFila;
import br.pucminas.plateia.modelo.Reserva;
import br.pucminas.plateia.modelo.Setor;
import br.pucminas.plateia.modelo.Show;
import com.hazelcast.core.HazelcastInstance;
import com.hazelcast.map.IMap;
import com.hazelcast.partition.Partition;
import com.hazelcast.replicatedmap.ReplicatedMap;

import java.util.List;
import java.util.Optional;

/** Typed access to the structures of section 9.1. This is all the "database" a processing unit has. */
public class Grade {

    private final HazelcastInstance hazelcast;
    private volatile boolean prontaVista;

    public Grade(HazelcastInstance hazelcast) {
        this.hazelcast = hazelcast;
    }

    public ReplicatedMap<String, Show> shows() {
        return hazelcast.getReplicatedMap(NomesGrade.SHOWS);
    }

    public ReplicatedMap<String, Setor> setores() {
        return hazelcast.getReplicatedMap(NomesGrade.SETORES);
    }

    public IMap<String, Lugar> lugares() {
        return hazelcast.getMap(NomesGrade.LUGARES);
    }

    public IMap<String, ContadorSetor> contadores() {
        return hazelcast.getMap(NomesGrade.CONTADORES);
    }

    public IMap<String, CotaShow> cotas() {
        return hazelcast.getMap(NomesGrade.COTAS);
    }

    public IMap<String, CotaCpf> cotasCpf() {
        return hazelcast.getMap(NomesGrade.COTAS_CPF);
    }

    public IMap<String, Reserva> reservas() {
        return hazelcast.getMap(NomesGrade.RESERVAS);
    }

    public IMap<String, Ingresso> ingressos() {
        return hazelcast.getMap(NomesGrade.INGRESSOS);
    }

    public IMap<String, PosicaoFila> fila() {
        return hazelcast.getMap(NomesGrade.FILA);
    }

    /** One waiting room position per CPF and per device (RN05). */
    public IMap<String, String> filaIndice() {
        return hazelcast.getMap(NomesGrade.FILA_INDICE);
    }

    public IMap<String, String> idempotencia() {
        return hazelcast.getMap(NomesGrade.IDEMPOTENCIA);
    }

    public IMap<String, String> pagamentos() {
        return hazelcast.getMap(NomesGrade.PAGAMENTOS);
    }

    public IMap<String, String> controle() {
        return hazelcast.getMap(NomesGrade.CONTROLE);
    }

    public Sequencia sequenciaFila(String showId) {
        return new Sequencia(hazelcast.getMap(NomesGrade.SEQUENCIAS), NomesGrade.sequenciaFila(showId));
    }

    public Sequencia admitidosAte(String showId) {
        return new Sequencia(hazelcast.getMap(NomesGrade.SEQUENCIAS), NomesGrade.admitidosAte(showId));
    }

    public Optional<Show> show(String showId) {
        return Optional.ofNullable(shows().get(showId));
    }

    public Optional<Setor> setor(String setorId) {
        return Optional.ofNullable(setores().get(setorId));
    }

    public List<Setor> setoresDo(String showId) {
        return setores().values().stream()
                .filter(setor -> setor.showId().equals(showId))
                .sorted(java.util.Comparator.comparing(Setor::setorId))
                .toList();
    }

    /** The data reader marks the grid ready; until then units answer 503 (section 16). Never goes back to false. */
    public boolean pronta() {
        if (!prontaVista) {
            prontaVista = controle().containsKey(NomesGrade.GRADE_PRONTA);
        }
        return prontaVista;
    }

    public void marcarPronta() {
        controle().put(NomesGrade.GRADE_PRONTA, "true");
        prontaVista = true;
    }

    /** True on the one unit that owns the partition of this key: the natural single runner of a periodic task. */
    public boolean donoDaChave(String chave) {
        Partition particao = hazelcast.getPartitionService().getPartition(chave);
        return particao.getOwner() != null && particao.getOwner().localMember();
    }
}
