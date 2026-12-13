package br.pucminas.plantao.apresentacao.tv;

import br.pucminas.plantao.apresentacao.ViewModelAoVivo;
import br.pucminas.plantao.apresentacao.observavel.ListaObservavel;
import br.pucminas.plantao.apresentacao.observavel.Propriedade;
import br.pucminas.plantao.modelo.dados.ChamadaRecente;
import br.pucminas.plantao.modelo.eventos.BarramentoEventos;
import br.pucminas.plantao.modelo.eventos.EventoFila;
import br.pucminas.plantao.modelo.relogio.Relogio;
import br.pucminas.plantao.modelo.servicos.ConsultasDoPlantao;

import java.util.List;

/**
 * RF09 and section 18: the waiting-room TV. This ViewModel has no property with a name, initials, colour or
 * complaint: it is not the View that hides them, the data never reaches the screen (T18).
 */
public class TvSalaEsperaViewModel extends ViewModelAoVivo {

    private static final String PREFIXO = "Consultório ";

    private final ConsultasDoPlantao consultas;

    private final Propriedade<String> senhaAtual = new Propriedade<>("—");
    private final Propriedade<String> consultorioAtual = new Propriedade<>("—");
    private final ListaObservavel<String> ultimasChamadas = new ListaObservavel<>();
    private final Propriedade<Boolean> tocarAviso = new Propriedade<>(false);

    public TvSalaEsperaViewModel(ConsultasDoPlantao consultas, BarramentoEventos barramento, Relogio relogio) {
        super(barramento, relogio);
        this.consultas = consultas;
    }

    @Override
    public synchronized void aoEventoDoModelo(EventoFila evento) {
        if (evento instanceof EventoFila.PacienteChamado) {
            recarregar();
            tocarAviso.definir(true);
        }
    }

    /** The View played the sound; the next call may ring again. */
    public void avisoTocado() {
        tocarAviso.definir(false);
    }

    @Override
    protected void recarregar() {
        List<ChamadaRecente> chamadas = consultas.ultimasChamadas();
        if (chamadas.isEmpty()) {
            return;
        }
        ChamadaRecente atual = chamadas.getFirst();
        senhaAtual.definir(atual.senha());
        consultorioAtual.definir(numero(atual.consultorio()));
        ultimasChamadas.substituir(chamadas.stream().skip(1)
                .map(chamada -> chamada.senha() + " – " + numero(chamada.consultorio()))
                .toList());
    }

    private static String numero(String consultorio) {
        return consultorio != null && consultorio.startsWith(PREFIXO)
                ? consultorio.substring(PREFIXO.length())
                : String.valueOf(consultorio);
    }

    public Propriedade<String> senhaAtual() {
        return senhaAtual;
    }

    public Propriedade<String> consultorioAtual() {
        return consultorioAtual;
    }

    public ListaObservavel<String> ultimasChamadas() {
        return ultimasChamadas;
    }

    public Propriedade<Boolean> tocarAviso() {
        return tocarAviso;
    }
}
