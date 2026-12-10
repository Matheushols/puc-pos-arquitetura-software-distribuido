package br.pucminas.plateia.leitor;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;

/** The three steps of section 19.2, then the process ends with code 0. */
public class ExecucaoLeitor implements CommandLineRunner {

    private static final Logger LOG = LoggerFactory.getLogger(ExecucaoLeitor.class);

    private final EsperaGravador espera;
    private final CarregadorGrade carregador;

    public ExecucaoLeitor(EsperaGravador espera, CarregadorGrade carregador) {
        this.espera = espera;
        this.carregador = carregador;
    }

    @Override
    public void run(String... args) throws Exception {
        if (carregador.gradeJaPronta()) {
            LOG.info("A grade já está pronta e viva: nada a carregar");
            return;
        }
        espera.esperarAtrasoZerar();
        carregador.carregar();
        carregador.marcarPronta();
    }
}
