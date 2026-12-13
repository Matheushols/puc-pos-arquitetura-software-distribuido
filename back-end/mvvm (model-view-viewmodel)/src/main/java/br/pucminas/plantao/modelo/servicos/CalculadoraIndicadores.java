package br.pucminas.plantao.modelo.servicos;

import br.pucminas.plantao.modelo.dados.AtendimentoChamado;
import br.pucminas.plantao.modelo.dados.IndicadorCor;
import br.pucminas.plantao.modelo.dados.IndicadoresPlantao;
import br.pucminas.plantao.modelo.entidades.Cor;

import java.time.Duration;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

/**
 * RN12. The wait is counted from the end of triage to the first call; "within the target" compares the minutes in
 * the colour at the time of the call with the target of that colour (RN07: a worse colour counts from the
 * reclassification).
 */
public final class CalculadoraIndicadores {

    public IndicadoresPlantao calcular(LocalDate dia, List<AtendimentoChamado> chamados) {
        List<IndicadorCor> porCor = Arrays.stream(Cor.values())
                .filter(cor -> cor != Cor.VERMELHO)
                .map(cor -> daCor(cor, chamados))
                .toList();
        int noPrazo = porCor.stream().mapToInt(IndicadorCor::noPrazo).sum();
        AtendimentoChamado maiorEspera = chamados.stream()
                .max(Comparator.comparing(CalculadoraIndicadores::esperaMin))
                .orElse(null);
        return new IndicadoresPlantao(dia, porCor, chamados.size(), noPrazo,
                maiorEspera == null ? 0 : esperaMin(maiorEspera),
                maiorEspera == null ? null : maiorEspera.senha());
    }

    private static IndicadorCor daCor(Cor cor, List<AtendimentoChamado> chamados) {
        List<AtendimentoChamado> daCor = chamados.stream().filter(chamado -> chamado.cor() == cor).toList();
        double esperaMedia = daCor.stream().mapToLong(CalculadoraIndicadores::esperaMin).average().orElse(0);
        int noPrazo = (int) daCor.stream().filter(CalculadoraIndicadores::chamadoNoPrazo).count();
        return new IndicadorCor(cor, daCor.size(), esperaMedia, noPrazo);
    }

    static long esperaMin(AtendimentoChamado chamado) {
        return Duration.between(chamado.fimDaTriagem(), chamado.chamadoEm()).toMinutes();
    }

    static boolean chamadoNoPrazo(AtendimentoChamado chamado) {
        long minutosNaCor = Duration.between(chamado.entradaNaCor(), chamado.chamadoEm()).toMinutes();
        return minutosNaCor <= chamado.cor().tempoAlvoMin();
    }
}
