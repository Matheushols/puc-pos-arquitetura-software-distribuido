package br.pucminas.chave;

import br.pucminas.chave.comum.Notificador;
import br.pucminas.chave.comum.PessoaId;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/** Keeps the messages instead of sending them, so the tests can read what each person was told. */
public class NotificadorFalso implements Notificador {

    public record Mensagem(PessoaId destinatario, String assunto, String texto) {
    }

    private final List<Mensagem> enviadas = new CopyOnWriteArrayList<>();

    @Override
    public void enviar(PessoaId destinatario, String assunto, String texto) {
        enviadas.add(new Mensagem(destinatario, assunto, texto));
    }

    public List<Mensagem> enviadas() {
        return List.copyOf(enviadas);
    }

    public List<String> assuntosPara(PessoaId destinatario) {
        return enviadas.stream().filter(m -> m.destinatario().equals(destinatario)).map(Mensagem::assunto).toList();
    }

    public void limpar() {
        enviadas.clear();
    }
}
