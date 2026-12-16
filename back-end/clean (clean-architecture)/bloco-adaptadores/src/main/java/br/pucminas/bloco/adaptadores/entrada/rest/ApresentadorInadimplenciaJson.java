package br.pucminas.bloco.adaptadores.entrada.rest;

import br.pucminas.bloco.casosdeuso.cobranca.RespostaInadimplencia;
import br.pucminas.bloco.casosdeuso.cobranca.SaidaInadimplencia;
import org.springframework.http.HttpStatus;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public class ApresentadorInadimplenciaJson extends ApresentadorJson implements SaidaInadimplencia {

    record UnidadeJson(String unidade, int cobrancasVencidas, String desde, BigDecimal valorOriginal,
                       BigDecimal encargos, BigDecimal totalDevido) {
    }

    record InadimplenciaJson(String condominio, LocalDate data, int quantidade, BigDecimal totalDevido,
                             List<UnidadeJson> unidades) {
    }

    @Override
    public void apresentar(RespostaInadimplencia r) {
        responder(HttpStatus.OK, new InadimplenciaJson(r.nomeDoCondominio(), r.data(), r.unidades().size(),
                valor(r.totalDevido()), r.unidades().stream().map(u -> new UnidadeJson(u.unidade(),
                u.cobrancasVencidas(), u.maisAntiga().toString(), valor(u.valorOriginal()), valor(u.encargos()),
                valor(u.totalDevido()))).toList()));
    }
}
