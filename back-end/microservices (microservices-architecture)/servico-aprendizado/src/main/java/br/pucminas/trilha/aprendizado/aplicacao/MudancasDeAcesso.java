package br.pucminas.trilha.aprendizado.aplicacao;

import br.pucminas.trilha.aprendizado.acesso.ConsultaDeAcesso;
import br.pucminas.trilha.aprendizado.dominio.Matricula;
import br.pucminas.trilha.aprendizado.eventos.AcessoConcedido;
import br.pucminas.trilha.aprendizado.eventos.AcessoRevogado;
import br.pucminas.trilha.aprendizado.eventos.AssinaturaSuspensa;
import br.pucminas.trilha.aprendizado.eventos.Origem;
import br.pucminas.trilha.aprendizado.eventos.Reembolsado;
import br.pucminas.trilha.aprendizado.persistencia.Acessos;
import br.pucminas.trilha.aprendizado.persistencia.Matriculas;
import br.pucminas.trilha.plataforma.outbox.Publicador;
import org.springframework.stereotype.Service;

import java.util.List;

/** What the events of Assinaturas mean for the enrollments (section 15.2 and the saga of section 9.4). */
@Service
public class MudancasDeAcesso {

    private final Acessos acessos;
    private final Matriculas matriculas;
    private final ConsultaDeAcesso consulta;
    private final Publicador publicador;

    public MudancasDeAcesso(Acessos acessos, Matriculas matriculas, ConsultaDeAcesso consulta, Publicador publicador) {
        this.acessos = acessos;
        this.matriculas = matriculas;
        this.consulta = consulta;
        this.publicador = publicador;
    }

    /** Runs inside the transaction of the idempotent consumer. */
    public void concedido(AcessoConcedido evento) {
        acessos.conceder(evento.referenciaId(), evento.alunoId(), evento.origem(), evento.cursoId());
        if (Origem.ASSINATURA.equals(evento.origem())) {
            matriculas.vigentesPorOrigem(evento.alunoId(), Origem.ASSINATURA).forEach(m -> {
                m.desbloquear();
                matriculas.salvar(m);
            });
        }
    }

    public void suspensa(AssinaturaSuspensa evento) {
        acessos.retirar(evento.assinaturaId());
        consulta.esquecer(evento.alunoId());
        matriculas.vigentesPorOrigem(evento.alunoId(), Origem.ASSINATURA).forEach(m -> {
            m.bloquear();
            matriculas.salvar(m);
        });
    }

    /** The progress is kept; the access is not, and Certificados learns it through AcessoRevogado. */
    public void reembolsado(Reembolsado evento) {
        acessos.retirar(evento.referenciaId());
        consulta.esquecer(evento.alunoId());
        List<Matricula> afetadas = matriculas.vigentesPorOrigem(evento.alunoId(), evento.origem()).stream()
                .filter(m -> Origem.ASSINATURA.equals(evento.origem()) || m.cursoId().equals(evento.cursoId()))
                .toList();
        for (Matricula matricula : afetadas) {
            if (matricula.revogar()) {
                matriculas.salvar(matricula);
                publicador.publicar(new AcessoRevogado(matricula.id(), matricula.alunoId(), matricula.cursoId(),
                        "REEMBOLSO"));
            }
        }
    }
}
