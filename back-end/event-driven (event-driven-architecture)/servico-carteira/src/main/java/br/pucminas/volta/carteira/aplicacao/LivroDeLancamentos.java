package br.pucminas.volta.carteira.aplicacao;

import br.pucminas.volta.carteira.dominio.Lancamento;
import br.pucminas.volta.carteira.dominio.Saldo;
import br.pucminas.volta.carteira.dominio.TipoLancamento;
import br.pucminas.volta.carteira.persistencia.LancamentoRepository;
import br.pucminas.volta.carteira.persistencia.SomaPorTipo;
import br.pucminas.volta.carteira.persistencia.UsuarioRepository;
import br.pucminas.volta.eventos.Causa;
import br.pucminas.volta.eventos.carteira.SaldoAtualizado;
import br.pucminas.volta.mensageria.outbox.Publicador;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.EnumMap;
import java.util.Map;
import java.util.UUID;

/**
 * RN10, RN12: the only way money moves. Each entry locks the user, is appended to the statement, recomputes the
 * balance from it, publishes {@code SaldoAtualizado} and refreshes the cache after the commit.
 */
@Service
public class LivroDeLancamentos {

    private final UsuarioRepository usuarios;
    private final LancamentoRepository lancamentos;
    private final CacheDeSaldo cache;
    private final Publicador publicador;
    private final Clock relogio;

    public LivroDeLancamentos(UsuarioRepository usuarios, LancamentoRepository lancamentos, CacheDeSaldo cache,
                              Publicador publicador, Clock relogio) {
        this.usuarios = usuarios;
        this.lancamentos = lancamentos;
        this.cache = cache;
        this.publicador = publicador;
        this.relogio = relogio;
    }

    public record NovoLancamento(UUID usuarioId, TipoLancamento tipo, BigDecimal valor, String origem,
                                 UUID referenciaId, UUID eventoOrigem) {
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public Saldo lancar(NovoLancamento novo, Causa causa) {
        travar(novo.usuarioId());
        if (novo.eventoOrigem() != null
                && lancamentos.existsByEventoOrigemAndUsuarioId(novo.eventoOrigem(), novo.usuarioId())) {
            return saldoDoBanco(novo.usuarioId());
        }
        Instant agora = relogio.instant();
        lancamentos.saveAndFlush(new Lancamento(novo.usuarioId(), novo.tipo(), novo.valor(), novo.origem(),
                novo.referenciaId(), novo.eventoOrigem(), agora));
        Saldo saldo = saldoDoBanco(novo.usuarioId());
        publicador.publicar(new SaldoAtualizado(novo.usuarioId(), saldo.disponivel(), saldo.pendente(), saldo.versao()),
                causa);
        cache.gravarDepoisDoCommit(novo.usuarioId(), saldo, agora);
        return saldo;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void travar(UUID usuarioId) {
        usuarios.travar(usuarioId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Usuário " + usuarioId + " não encontrado."));
    }

    /** Section 11.1, the fallback: the sum of the entries, read with the index on (usuario_id, criado_em). */
    @Transactional(readOnly = true)
    public Saldo saldoDoBanco(UUID usuarioId) {
        Map<TipoLancamento, BigDecimal> somas = new EnumMap<>(TipoLancamento.class);
        long quantidade = 0;
        for (SomaPorTipo soma : lancamentos.somarPorTipo(usuarioId)) {
            somas.put(soma.tipo(), soma.soma());
            quantidade += soma.quantidade();
        }
        return Saldo.doExtrato(somas, quantidade);
    }

    @Transactional(readOnly = true)
    public Instant ultimoLancamento(UUID usuarioId) {
        return lancamentos.ultimoLancamento(usuarioId).orElseGet(relogio::instant);
    }
}
