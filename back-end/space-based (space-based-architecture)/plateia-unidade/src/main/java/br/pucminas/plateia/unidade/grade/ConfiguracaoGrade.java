package br.pucminas.plateia.unidade.grade;

import br.pucminas.plateia.modelo.NomesGrade;
import com.hazelcast.config.Config;
import com.hazelcast.config.InMemoryFormat;
import com.hazelcast.config.JoinConfig;
import com.hazelcast.config.MapConfig;
import com.hazelcast.config.ReplicatedMapConfig;

/** The Hazelcast configuration of section 19.7, built in code so tests start the very same grid. */
public final class ConfiguracaoGrade {

    private static final int UMA_COPIA_DE_RESERVA = 1;
    private static final int SEIS_HORAS = 6 * 60 * 60;

    private ConfiguracaoGrade() {
    }

    public static Config criar(PropriedadesGrade propriedades) {
        Config config = new Config();
        config.setClusterName(propriedades.nomeCluster());
        config.setProperty("hazelcast.logging.type", "slf4j");
        config.setProperty("hazelcast.phone.home.enabled", "false");
        // Section 15.8: a fallen unit is noticed in a few seconds, not in the default 60.
        config.setProperty("hazelcast.heartbeat.interval.seconds", "1");
        config.setProperty("hazelcast.max.no.heartbeat.seconds", "5");
        configurarRede(config, propriedades);
        configurarMapas(config);
        return config;
    }

    private static void configurarRede(Config config, PropriedadesGrade propriedades) {
        config.getNetworkConfig().setPort(propriedades.porta()).setPortAutoIncrement(true);
        JoinConfig join = config.getNetworkConfig().getJoin();
        join.getAutoDetectionConfig().setEnabled(false);
        if (propriedades.multicast()) {
            join.getMulticastConfig().setEnabled(true);
        } else {
            join.getMulticastConfig().setEnabled(false);
            join.getTcpIpConfig().setEnabled(true).setMembers(propriedades.membros());
        }
    }

    private static void configurarMapas(Config config) {
        config.addMapConfig(distribuido(NomesGrade.LUGARES).setInMemoryFormat(InMemoryFormat.OBJECT));
        config.addMapConfig(distribuido(NomesGrade.CONTADORES));
        config.addMapConfig(distribuido(NomesGrade.COTAS));
        config.addMapConfig(distribuido(NomesGrade.COTAS_CPF));
        config.addMapConfig(distribuido(NomesGrade.RESERVAS));
        config.addMapConfig(distribuido(NomesGrade.INGRESSOS));
        config.addMapConfig(distribuido(NomesGrade.PAGAMENTOS));
        config.addMapConfig(distribuido(NomesGrade.CONTROLE));
        config.addMapConfig(distribuido(NomesGrade.SEQUENCIAS));
        // Only for cleanup: no business rule depends on these expiries (section 9.3).
        config.addMapConfig(distribuido(NomesGrade.FILA).setTimeToLiveSeconds(SEIS_HORAS));
        config.addMapConfig(distribuido(NomesGrade.FILA_INDICE).setTimeToLiveSeconds(SEIS_HORAS));
        config.addMapConfig(distribuido(NomesGrade.IDEMPOTENCIA).setTimeToLiveSeconds(SEIS_HORAS));

        config.addReplicatedMapConfig(replicado(NomesGrade.SHOWS));
        config.addReplicatedMapConfig(replicado(NomesGrade.SETORES));
    }

    private static MapConfig distribuido(String nome) {
        return new MapConfig(nome).setBackupCount(UMA_COPIA_DE_RESERVA);
    }

    private static ReplicatedMapConfig replicado(String nome) {
        return new ReplicatedMapConfig(nome).setInMemoryFormat(InMemoryFormat.OBJECT);
    }
}
