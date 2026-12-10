package br.pucminas.plateia.unidade.grade;

import br.pucminas.plateia.modelo.ContadorSetor;
import com.hazelcast.map.EntryProcessor;

import java.util.Map;

/** Moves tickets between available, reserved and sold. Returns the counter after the change, or null if refused. */
public record AjustarContadorProcessor(Operacao operacao, int quantidade)
        implements EntryProcessor<String, ContadorSetor, ContadorSetor> {

    public enum Operacao { RESERVAR, LIBERAR, VENDER }

    @Override
    public ContadorSetor process(Map.Entry<String, ContadorSetor> entrada) {
        ContadorSetor contador = entrada.getValue();
        if (contador == null) {
            return null;
        }
        ContadorSetor novo = switch (operacao) {
            case RESERVAR -> contador.disponiveis() >= quantidade ? contador.reservar(quantidade) : null;
            case LIBERAR -> contador.liberar(Math.min(quantidade, contador.reservados()));
            case VENDER -> contador.vender(quantidade);
        };
        if (novo != null) {
            entrada.setValue(novo);
        }
        return novo;
    }
}
