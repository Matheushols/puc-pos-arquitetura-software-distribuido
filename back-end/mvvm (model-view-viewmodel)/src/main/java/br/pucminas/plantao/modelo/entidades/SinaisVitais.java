package br.pucminas.plantao.modelo.entidades;

import br.pucminas.plantao.modelo.excecoes.RegraNegocioException;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import java.math.BigDecimal;

/**
 * The vital signs taken at triage. Every one is optional (an emergency may not wait for them), but a value that
 * is physically impossible is refused, whichever screen sent it.
 */
@Embeddable
public record SinaisVitais(
        @Column(name = "pa_sistolica") Integer pressaoSistolica,
        @Column(name = "pa_diastolica") Integer pressaoDiastolica,
        @Column(name = "fc") Integer frequenciaCardiaca,
        @Column(name = "saturacao") Integer saturacao,
        @Column(name = "temperatura") BigDecimal temperatura,
        @Column(name = "dor") Integer dor) {

    public static final Faixa PRESSAO_SISTOLICA = new Faixa(40, 300);
    public static final Faixa PRESSAO_DIASTOLICA = new Faixa(20, 200);
    public static final Faixa FREQUENCIA_CARDIACA = new Faixa(20, 250);
    public static final Faixa SATURACAO = new Faixa(50, 100);
    public static final Faixa TEMPERATURA = new Faixa(30, 45);
    public static final Faixa DOR = new Faixa(0, 10);

    public SinaisVitais {
        exigir(PRESSAO_SISTOLICA, pressaoSistolica, "pressão sistólica");
        exigir(PRESSAO_DIASTOLICA, pressaoDiastolica, "pressão diastólica");
        exigir(FREQUENCIA_CARDIACA, frequenciaCardiaca, "frequência cardíaca");
        exigir(SATURACAO, saturacao, "saturação");
        exigir(TEMPERATURA, temperatura, "temperatura");
        exigir(DOR, dor, "dor");
    }

    public static SinaisVitais nenhum() {
        return new SinaisVitais(null, null, null, null, null, null);
    }

    private static void exigir(Faixa faixa, Number valor, String nome) {
        if (valor != null && !faixa.contem(valor)) {
            throw new RegraNegocioException("Valor inválido para " + nome + ": " + valor);
        }
    }

    /** The physically possible range of a sign, inclusive. */
    public record Faixa(int minimo, int maximo) {

        public boolean contem(Number valor) {
            double numero = valor.doubleValue();
            return numero >= minimo && numero <= maximo;
        }
    }
}
