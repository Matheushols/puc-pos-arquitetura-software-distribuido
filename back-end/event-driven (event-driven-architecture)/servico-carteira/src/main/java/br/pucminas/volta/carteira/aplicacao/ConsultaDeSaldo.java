package br.pucminas.volta.carteira.aplicacao;

import br.pucminas.volta.carteira.dominio.Saldo;
import br.pucminas.volta.carteira.persistencia.UsuarioRepository;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** RF07 without Redis: every read sums the statement in the database. */
@Service
public class ConsultaDeSaldo {

    private final UsuarioRepository usuarios;
    private final LivroDeLancamentos livro;

    public ConsultaDeSaldo(UsuarioRepository usuarios, LivroDeLancamentos livro) {
        this.usuarios = usuarios;
        this.livro = livro;
    }

    /** Kept in the answer so clients of both versions read the same JSON; here it is always {@code banco}. */
    public enum Fonte { banco }

    public record SaldoConsultado(BigDecimal disponivel, BigDecimal pendente, Instant atualizadoEm, Fonte fonte) {
    }

    public SaldoConsultado consultar(UUID usuarioId) {
        if (!usuarios.existsById(usuarioId)) {
            throw new RecursoNaoEncontradoException("Usuário " + usuarioId + " não encontrado.");
        }
        Saldo saldo = livro.saldoDoBanco(usuarioId);
        return new SaldoConsultado(saldo.disponivel(), saldo.pendente(), livro.ultimoLancamento(usuarioId), Fonte.banco);
    }
}
