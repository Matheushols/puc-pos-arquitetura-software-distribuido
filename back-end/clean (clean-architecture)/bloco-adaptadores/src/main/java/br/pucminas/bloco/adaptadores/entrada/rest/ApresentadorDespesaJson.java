package br.pucminas.bloco.adaptadores.entrada.rest;

import br.pucminas.bloco.casosdeuso.despesas.RespostaDespesa;
import br.pucminas.bloco.casosdeuso.despesas.SaidaDespesa;
import br.pucminas.bloco.entidades.Competencia;
import org.springframework.http.HttpStatus;

import java.math.BigDecimal;

public class ApresentadorDespesaJson extends ApresentadorJson implements SaidaDespesa {

    record DespesaJson(String id, String competencia, String categoria, String descricao, BigDecimal valor) {
    }

    @Override
    public void apresentar(RespostaDespesa r) {
        responder(HttpStatus.CREATED, new DespesaJson(r.id().toString(), r.competencia().toString(),
                r.categoria().name(), r.descricao(), valor(r.valor())));
    }

    @Override
    public void competenciaFechada(Competencia competencia) {
        problema(HttpStatus.CONFLICT, "competencia-fechada", "A competência " + competencia.rotulo()
                + " já está fechada. Lance a despesa na competência seguinte");
    }
}
