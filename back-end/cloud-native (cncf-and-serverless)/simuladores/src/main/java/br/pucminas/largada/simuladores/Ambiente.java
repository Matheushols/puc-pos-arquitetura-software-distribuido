package br.pucminas.largada.simuladores;

import java.util.Map;
import java.util.UUID;

/** The settings of a run, from the environment of the Job. */
record Ambiente(String entrada, String s3Interno, UUID provaId, int corredores, int fotos, double aceleracao,
                String chaveCronometrista, String chaveFotografo, String chaveOrganizador) {

    static Ambiente doSistema() {
        Map<String, String> env = System.getenv();
        String prova = env.getOrDefault("PROVA_ID", "");
        return new Ambiente(env.getOrDefault("ENTRADA", "http://localhost:8080"),
                env.getOrDefault("S3_INTERNO", "http://seaweedfs.dados.svc.cluster.local:8333"),
                prova.isBlank() ? null : UUID.fromString(prova),
                Integer.parseInt(env.getOrDefault("CORREDORES", "11400")),
                Integer.parseInt(env.getOrDefault("FOTOS", "80000")),
                Double.parseDouble(env.getOrDefault("ACELERACAO", "30")),
                env.getOrDefault("CHAVE_CRONOMETRISTA", ""), env.getOrDefault("CHAVE_FOTOGRAFO", ""),
                env.getOrDefault("CHAVE_ORGANIZADOR", ""));
    }
}
