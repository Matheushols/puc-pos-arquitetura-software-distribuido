package br.pucminas.bloco.casosdeuso.memoria;

import br.pucminas.bloco.casosdeuso.portas.BoletoRegistrado;
import br.pucminas.bloco.casosdeuso.portas.GeradorBoletos;
import br.pucminas.bloco.entidades.Cobranca;

import java.util.concurrent.atomic.AtomicInteger;

public class GeradorBoletosFalso implements GeradorBoletos {

    private final AtomicInteger sequencia = new AtomicInteger();

    @Override
    public BoletoRegistrado registrar(Cobranca cobranca) {
        String nossoNumero = String.format("%011d", sequencia.incrementAndGet());
        return new BoletoRegistrado(nossoNumero, "00190.00009 " + nossoNumero + " " + cobranca.total());
    }
}
