package br.pucminas.hospeda;

import br.pucminas.hospeda.webhooks.AvisoAoParceiro;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/** Records the e-mails that would go to partners, instead of sending them. */
public class AvisoFalso implements AvisoAoParceiro {

    public record Aviso(String parceiroId, String url, String evento, int tentativas) {
    }

    private final List<Aviso> enviados = new CopyOnWriteArrayList<>();

    @Override
    public void entregaDesistida(String parceiroId, String url, String evento, int tentativas) {
        enviados.add(new Aviso(parceiroId, url, evento, tentativas));
    }

    public List<Aviso> enviados() {
        return List.copyOf(enviados);
    }

    public void limpar() {
        enviados.clear();
    }
}
