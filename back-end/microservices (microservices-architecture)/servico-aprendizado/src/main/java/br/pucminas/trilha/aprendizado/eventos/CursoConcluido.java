package br.pucminas.trilha.aprendizado.eventos;

import br.pucminas.trilha.plataforma.eventos.Evento;

import java.time.LocalDate;
import java.util.UUID;

/** contratos/eventos/esquemas/CursoConcluido.json: the only event with personal data, the name for the certificate. */
public record CursoConcluido(UUID matriculaId, String alunoId, String nomeAluno, String cursoId, String tituloCurso,
                             String instrutorNome, int duracaoTotalSegundos, LocalDate concluidoEm) implements Evento {

    @Override
    public String topico() {
        return "aprendizado";
    }

    @Override
    public String chave() {
        return alunoId;
    }
}
