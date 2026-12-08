package br.pucminas.volta.carteira.aplicacao;

import br.pucminas.volta.carteira.dominio.Saldo;
import br.pucminas.volta.carteira.persistencia.UsuarioRepository;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** RF07: from the Redis cache when it has the balance, from the statement otherwise (the answer says which). */
@Service
public class ConsultaDeSaldo {

    private final UsuarioRepository usuarios;
    private final LivroDeLancamentos livro;
    private final CacheDeSaldo cache;

    public ConsultaDeSaldo(UsuarioRepository usuarios, LivroDeLancamentos livro, CacheDeSaldo cache) {
        this.usuarios = usuarios;
        this.livro = livro;
        this.cache = cache;
    }

    public enum Fonte { cache, banco }

    public record SaldoConsultado(BigDecimal disponivel, BigDecimal pendente, Instant atualizadoEm, Fonte fonte) {
    }

    public SaldoConsultado consultar(UUID usuarioId) {
        if (!usuarios.existsById(usuarioId)) {
            throw new RecursoNaoEncontradoException("Usuário " + usuarioId + " não encontrado.");
        }
        return cache.ler(usuarioId)
                .map(c -> new SaldoConsultado(c.disponivel(), c.pendente(), c.atualizadoEm(), Fonte.cache))
                .orElseGet(() -> doBanco(usuarioId));
    }

    private SaldoConsultado doBanco(UUID usuarioId) {
        Saldo saldo = livro.saldoDoBanco(usuarioId);
        Instant atualizadoEm = livro.ultimoLancamento(usuarioId);
        cache.gravar(usuarioId, saldo, atualizadoEm);
        return new SaldoConsultado(saldo.disponivel(), saldo.pendente(), atualizadoEm, Fonte.banco);
    }
}
