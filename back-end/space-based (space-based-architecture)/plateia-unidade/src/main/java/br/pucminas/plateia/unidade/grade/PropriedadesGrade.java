package br.pucminas.plateia.unidade.grade;

import java.util.List;

/**
 * How a unit finds the others. Docker uses multicast (section 19.2); tests and Kubernetes-like setups use a member
 * list.
 */
public record PropriedadesGrade(String nomeCluster, String descoberta, List<String> membros, int porta) {

    public boolean multicast() {
        return "multicast".equalsIgnoreCase(descoberta);
    }
}
