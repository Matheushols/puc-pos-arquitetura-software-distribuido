package br.pucminas.navalha.web.publico;

import br.pucminas.navalha.modelo.excecoes.RecursoNaoEncontradoException;
import jakarta.servlet.http.HttpSession;

import java.util.HashSet;
import java.util.Set;

/**
 * The confirmation and deposit pages show a client's booking by id. Only the browser that made the booking may
 * open them, so trying other ids reveals nobody's data (LGPD, section 18).
 */
final class AgendamentosDaSessao {

    private static final String ATRIBUTO = "navalha.agendamentos";

    private AgendamentosDaSessao() {
    }

    static void registrar(HttpSession sessao, long id) {
        Set<Long> ids = ids(sessao);
        ids.add(id);
        sessao.setAttribute(ATRIBUTO, ids);
    }

    static void exigir(HttpSession sessao, long id) {
        if (!ids(sessao).contains(id)) {
            throw new RecursoNaoEncontradoException("Agendamento");
        }
    }

    @SuppressWarnings("unchecked")
    private static Set<Long> ids(HttpSession sessao) {
        Object atributo = sessao.getAttribute(ATRIBUTO);
        return atributo instanceof Set<?> conjunto ? (Set<Long>) conjunto : new HashSet<>();
    }
}
