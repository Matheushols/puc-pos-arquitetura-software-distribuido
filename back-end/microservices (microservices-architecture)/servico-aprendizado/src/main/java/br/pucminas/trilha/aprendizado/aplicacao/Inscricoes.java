package br.pucminas.trilha.aprendizado.aplicacao;

import br.pucminas.trilha.aprendizado.acesso.ConsultaDeAcesso;
import br.pucminas.trilha.aprendizado.dominio.Matricula;
import br.pucminas.trilha.aprendizado.persistencia.Acessos;
import br.pucminas.trilha.aprendizado.persistencia.Cursos;
import br.pucminas.trilha.aprendizado.persistencia.Matriculas;
import br.pucminas.trilha.plataforma.erros.AcessoNegadoException;
import br.pucminas.trilha.plataforma.erros.NaoEncontradoException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

import java.util.List;

/** RF07: enrollment of a subscriber or a buyer. The local copy of accesses answers first; Assinaturas is plan B. */
@Service
public class Inscricoes {

    private final Matriculas matriculas;
    private final Cursos cursos;
    private final Acessos acessos;
    private final ConsultaDeAcesso consulta;
    private final Calendario calendario;

    public Inscricoes(Matriculas matriculas, Cursos cursos, Acessos acessos, ConsultaDeAcesso consulta,
                      Calendario calendario) {
        this.matriculas = matriculas;
        this.cursos = cursos;
        this.acessos = acessos;
        this.consulta = consulta;
        this.calendario = calendario;
    }

    /** Asking twice returns the same enrollment. */
    public Matricula matricular(String alunoId, String cursoId) {
        var existente = matriculas.vigente(alunoId, cursoId);
        if (existente.isPresent()) {
            return existente.get();
        }
        if (cursos.buscar(cursoId).filter(c -> c.publicado()).isEmpty()) {
            throw new NaoEncontradoException("Curso não disponível: " + cursoId);
        }
        String origem = acessos.origemDoAcesso(alunoId, cursoId)
                .or(() -> consulta.origemDoAcesso(alunoId, cursoId))
                .orElseThrow(() -> new AcessoNegadoException("Sem acesso ao curso: assine o plano ou compre o curso."));
        Matricula matricula = Matricula.nova(alunoId, cursoId, origem, calendario.agora());
        try {
            matriculas.salvar(matricula);
            return matricula;
        } catch (DuplicateKeyException corrida) {
            return matriculas.vigente(alunoId, cursoId).orElseThrow();
        }
    }

    public List<Matricula> doAluno(String alunoId) {
        return matriculas.doAluno(alunoId);
    }
}
