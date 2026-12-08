package br.pucminas.pulso.matriculas.api.dto;

import br.pucminas.pulso.matriculas.dominio.Abrangencia;
import br.pucminas.pulso.matriculas.dominio.FaixaHorario;
import br.pucminas.pulso.matriculas.dominio.Plano;

import java.math.BigDecimal;
import java.util.List;

public record PlanoResponse(Long id, String nome, BigDecimal valorMensal, int mesesFidelidade, Abrangencia abrangencia,
                            FaixaHorario faixaHorario, boolean ativo, List<Long> unidadeIds) {

    public static PlanoResponse de(Plano plano) {
        return new PlanoResponse(plano.getId(), plano.getNome(), plano.getValorMensal(), plano.getMesesFidelidade(),
                plano.getAbrangencia(), plano.getFaixaHorario(), plano.isAtivo(),
                plano.getUnidades().stream().sorted().toList());
    }
}
