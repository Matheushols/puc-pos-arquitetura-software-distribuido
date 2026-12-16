package br.pucminas.bloco.casosdeuso.memoria;

import br.pucminas.bloco.casosdeuso.portas.AvisoDeCobranca;
import br.pucminas.bloco.casosdeuso.portas.Notificador;
import br.pucminas.bloco.entidades.UnidadeId;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

public class NotificadorFalso implements Notificador {

    private final List<AvisoDeCobranca> avisos = new CopyOnWriteArrayList<>();

    @Override
    public void cobrancaEmitida(UnidadeId unidade, AvisoDeCobranca aviso) {
        avisos.add(aviso);
    }

    public List<AvisoDeCobranca> avisos() {
        return avisos;
    }

    public void limpar() {
        avisos.clear();
    }
}
