package br.pucminas.plantao.modelo;

import br.pucminas.plantao.RelogioFalso;
import br.pucminas.plantao.modelo.dados.ItemFila;
import br.pucminas.plantao.modelo.entidades.Atendimento;
import br.pucminas.plantao.modelo.entidades.Cor;
import br.pucminas.plantao.modelo.entidades.Paciente;
import br.pucminas.plantao.modelo.entidades.SinaisVitais;
import br.pucminas.plantao.modelo.entidades.Triagem;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/** Visits and queue items of section 16, built without a database. */
public final class Exemplos {

    public static final LocalDate SEXTA = LocalDate.of(2026, 12, 18);

    private Exemplos() {
    }

    public static Instant as(String hora) {
        return RelogioFalso.em(SEXTA + "T" + hora);
    }

    public static Atendimento chegou(String senha) {
        Paciente paciente = new Paciente("Paciente " + senha, null, null, null, null, null);
        return Atendimento.chegada(paciente, senha, SEXTA, as("18:40"));
    }

    /** A patient classified with this colour at this time (the end of triage). */
    public static Atendimento classificado(String senha, Cor cor, String hora) {
        Atendimento atendimento = chegou(senha);
        atendimento.classificar(new Triagem("queixa", SinaisVitais.nenhum(), cor, "Enf. Paula", as(hora)), as(hora));
        return atendimento;
    }

    public static ItemFila item(String senha, Cor cor, Instant entradaNaCor) {
        return new ItemFila(UUID.randomUUID(), senha, "Paciente " + senha, cor, "queixa", entradaNaCor,
                entradaNaCor);
    }

    public static ItemFila item(UUID id, String senha, Cor cor, Instant entradaNaCor) {
        return new ItemFila(id, senha, "Paciente " + senha, cor, "queixa", entradaNaCor, entradaNaCor);
    }
}
