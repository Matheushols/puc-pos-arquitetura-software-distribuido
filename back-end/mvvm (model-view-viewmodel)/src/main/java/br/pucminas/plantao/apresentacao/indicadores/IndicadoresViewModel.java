package br.pucminas.plantao.apresentacao.indicadores;

import br.pucminas.plantao.apresentacao.Formatos;
import br.pucminas.plantao.apresentacao.ViewModelAoVivo;
import br.pucminas.plantao.apresentacao.observavel.ListaObservavel;
import br.pucminas.plantao.apresentacao.observavel.Propriedade;
import br.pucminas.plantao.modelo.dados.IndicadorCor;
import br.pucminas.plantao.modelo.dados.IndicadoresPlantao;
import br.pucminas.plantao.modelo.eventos.BarramentoEventos;
import br.pucminas.plantao.modelo.relogio.Relogio;
import br.pucminas.plantao.modelo.servicos.ConsultasDoPlantao;

import java.time.LocalDate;

/** RF10 and RN12: the indicators of a shift day, recomputed whenever a patient is called. */
public class IndicadoresViewModel extends ViewModelAoVivo {

    private final ConsultasDoPlantao consultas;

    private final Propriedade<LocalDate> dia = new Propriedade<>(null);
    private final ListaObservavel<LinhaIndicador> porCor = new ListaObservavel<>();
    private final Propriedade<String> atendidos = new Propriedade<>("0");
    private final Propriedade<String> percentualNoPrazo = new Propriedade<>("—");
    private final Propriedade<String> maiorEspera = new Propriedade<>("—");

    public IndicadoresViewModel(ConsultasDoPlantao consultas, BarramentoEventos barramento, Relogio relogio) {
        super(barramento, relogio);
        this.consultas = consultas;
        dia.observar(qualquer -> recarregarSeAtivo());
    }

    @Override
    public synchronized void ativar() {
        if (dia.get() == null) {
            dia.definir(relogio.hoje());
        }
        super.ativar();
    }

    @Override
    protected void recarregar() {
        LocalDate escolhido = dia.get() == null ? relogio.hoje() : dia.get();
        IndicadoresPlantao indicadores = consultas.indicadores(escolhido);
        porCor.substituir(indicadores.porCor().stream().map(IndicadoresViewModel::linha).toList());
        atendidos.definir(String.valueOf(indicadores.atendidos()));
        percentualNoPrazo.definir(indicadores.atendidos() == 0 ? "—" : indicadores.noPrazo() + " de "
                + indicadores.atendidos() + " (" + Formatos.percentual(indicadores.percentualNoPrazo()) + ")");
        maiorEspera.definir(indicadores.senhaDaMaiorEspera() == null ? "—"
                : indicadores.maiorEsperaMin() + " min (" + indicadores.senhaDaMaiorEspera() + ")");
    }

    private synchronized void recarregarSeAtivo() {
        if (ativo()) {
            recarregar();
        }
    }

    private static LinhaIndicador linha(IndicadorCor indicador) {
        boolean vazio = indicador.atendidos() == 0;
        return new LinhaIndicador(indicador.cor(), indicador.cor().rotulo(), indicador.atendidos(),
                vazio ? "—" : Formatos.minutosAproximados(indicador.esperaMediaMin()),
                vazio ? "—" : indicador.noPrazo() + " de " + indicador.atendidos() + " ("
                        + Formatos.percentual(indicador.percentualNoPrazo()) + ")");
    }

    public Propriedade<LocalDate> dia() {
        return dia;
    }

    public ListaObservavel<LinhaIndicador> porCor() {
        return porCor;
    }

    public Propriedade<String> atendidos() {
        return atendidos;
    }

    public Propriedade<String> percentualNoPrazo() {
        return percentualNoPrazo;
    }

    public Propriedade<String> maiorEspera() {
        return maiorEspera;
    }
}
