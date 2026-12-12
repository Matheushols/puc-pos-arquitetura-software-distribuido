package br.pucminas.trilha.assinaturas.aplicacao;

import br.pucminas.trilha.assinaturas.eventos.Origem;
import br.pucminas.trilha.assinaturas.persistencia.CursosAVenda;
import br.pucminas.trilha.assinaturas.persistencia.RepositorioDeAssinaturas;
import br.pucminas.trilha.assinaturas.persistencia.RepositorioDeCompras;
import org.springframework.stereotype.Service;

import java.util.UUID;

/**
 * Section 9.5: "does this student have access to this course?". Aprendizado asks only when the AcessoConcedido event
 * has not arrived yet (a purchase made a second ago).
 */
@Service
public class Acessos {

    private final RepositorioDeCompras compras;
    private final RepositorioDeAssinaturas assinaturas;
    private final CursosAVenda cursos;
    private final Calendario calendario;

    public Acessos(RepositorioDeCompras compras, RepositorioDeAssinaturas assinaturas, CursosAVenda cursos,
                   Calendario calendario) {
        this.compras = compras;
        this.assinaturas = assinaturas;
        this.cursos = cursos;
        this.calendario = calendario;
    }

    public Acesso consultar(String alunoId, String cursoId) {
        var compra = compras.pagaDo(alunoId, cursoId);
        if (compra.isPresent()) {
            return new Acesso(true, Origem.COMPRA, compra.get().id());
        }
        return assinaturas.vigenteDo(alunoId)
                .filter(assinatura -> assinatura.daAcesso(calendario.hoje()) && cursos.publicado(cursoId))
                .map(assinatura -> new Acesso(true, Origem.ASSINATURA, assinatura.id()))
                .orElse(new Acesso(false, null, null));
    }

    public record Acesso(boolean acesso, String origem, UUID referenciaId) {
    }
}
