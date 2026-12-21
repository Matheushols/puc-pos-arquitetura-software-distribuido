package br.pucminas.largada.inscricoes.dominio;

/** The texts the runner reads. Version 1.8.0 rewrote the one of the waiting list (section 18.3). */
public final class Mensagens {

    private final boolean defeitoDoApostrofo;

    public Mensagens(boolean defeitoDoApostrofo) {
        this.defeitoDoApostrofo = defeitoDoApostrofo;
    }

    public String vagaReservada(String nome) {
        return "Vaga reservada, %s! Pague em até 15 minutos para confirmar.".formatted(primeiroNome(nome));
    }

    public String listaDeEspera(String nome, long posicao) {
        return "%s, as vagas esgotaram: você está na lista de espera, na posição %d.".formatted(primeiroNome(nome), posicao);
    }

    /** The defect that the canary analysis catches: a name like "D'Ávila" breaks the new text. */
    private String primeiroNome(String nome) {
        if (defeitoDoApostrofo && nome.contains("'")) {
            throw new IllegalStateException("Formato de nome não suportado: " + nome.length() + " caracteres");
        }
        return nome.strip().split("\\s+")[0];
    }
}
