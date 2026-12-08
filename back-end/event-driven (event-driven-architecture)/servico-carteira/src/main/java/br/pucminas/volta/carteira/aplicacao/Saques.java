package br.pucminas.volta.carteira.aplicacao;

import br.pucminas.volta.carteira.dominio.RegrasDeSaque;
import br.pucminas.volta.carteira.dominio.Saque;
import br.pucminas.volta.carteira.dominio.SaqueEmAndamentoException;
import br.pucminas.volta.carteira.dominio.StatusSaque;
import br.pucminas.volta.carteira.dominio.TipoLancamento;
import br.pucminas.volta.carteira.persistencia.SaqueRepository;
import br.pucminas.volta.carteira.persistencia.UsuarioRepository;
import br.pucminas.volta.carteira.seguranca.Cifrador;
import br.pucminas.volta.eventos.Causa;
import br.pucminas.volta.mensageria.publicacao.Publicador;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.Clock;
import java.util.List;
import java.util.UUID;

/**
 * RF08 and section 14.3. The amount leaves the available balance when the withdrawal is requested (RN11); a failed
 * PIX gives it back with a new entry, never by editing the old one (RN12).
 */
@Service
public class Saques {

    private static final List<StatusSaque> EM_ANDAMENTO = List.of(StatusSaque.SOLICITADO, StatusSaque.EM_PROCESSAMENTO);
    private static final String ORIGEM = "SAQUE_PIX";

    private final SaqueRepository saques;
    private final UsuarioRepository usuarios;
    private final LivroDeLancamentos livro;
    private final ProvedorPix provedor;
    private final Cifrador cifrador;
    private final Publicador publicador;
    private final TransactionTemplate transacao;
    private final Clock relogio;
    private final RegrasDeSaque regras;

    public Saques(SaqueRepository saques, UsuarioRepository usuarios, LivroDeLancamentos livro, ProvedorPix provedor,
                  Cifrador cifrador, Publicador publicador, TransactionTemplate transacao, Clock relogio,
                  CarteiraProperties propriedades) {
        this.saques = saques;
        this.usuarios = usuarios;
        this.livro = livro;
        this.provedor = provedor;
        this.cifrador = cifrador;
        this.publicador = publicador;
        this.transacao = transacao;
        this.relogio = relogio;
        this.regras = new RegrasDeSaque(propriedades.saqueMinimo());
    }

    /** Two requests at the same time: the user lock makes the second one see the first and get 409 (T21). */
    public Saque solicitar(UUID usuarioId, BigDecimal valor) {
        try {
            return transacao.execute(status -> registrar(usuarioId, valor));
        } catch (DataIntegrityViolationException corrida) {
            throw new SaqueEmAndamentoException();
        }
    }

    private Saque registrar(UUID usuarioId, BigDecimal valor) {
        livro.travar(usuarioId);
        regras.validar(valor, livro.saldoDoBanco(usuarioId), saques.existsByUsuarioIdAndStatusIn(usuarioId, EM_ANDAMENTO));
        Saque saque = saques.saveAndFlush(new Saque(usuarioId, valor, relogio.instant()));
        Causa causa = Causa.daCorrelacao(saque.correlacaoId());
        publicador.publicar(saque.solicitado(), causa);
        livro.lancar(new LivroDeLancamentos.NovoLancamento(usuarioId, TipoLancamento.SAQUE, valor, ORIGEM, saque.id(),
                null), causa);
        return saque;
    }

    /** Sends requested withdrawals to the provider, oldest first. Returns how many were sent. */
    public int enviarSolicitados() {
        List<Saque> solicitados = saques.findByStatusOrderBySolicitadoEm(StatusSaque.SOLICITADO, Limit.of(50));
        solicitados.forEach(saque -> transacao.executeWithoutResult(status -> enviar(saque.id())));
        return solicitados.size();
    }

    private void enviar(UUID saqueId) {
        Saque saque = saques.findById(saqueId).orElseThrow();
        String chavePix = cifrador.decifrar(usuarios.findById(saque.usuarioId()).orElseThrow().chavePixCifrada());
        saque.enviado(provedor.enviar(saque.id(), saque.valor(), chavePix));
    }

    /** The provider's answer. Repeated answers change nothing (section 14.3). */
    @Transactional
    public Saque concluir(String idPix, boolean pago, String motivo) {
        Saque saque = saques.findByIdPix(idPix)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Pagamento PIX " + idPix + " desconhecido."));
        livro.travar(saque.usuarioId());
        Causa causa = Causa.daCorrelacao(saque.correlacaoId());
        if (pago) {
            saque.pago(relogio.instant()).ifPresent(evento -> publicador.publicar(evento, causa));
        } else {
            saque.falhou(motivo == null ? "Falha no PIX" : motivo, relogio.instant()).ifPresent(evento -> {
                publicador.publicar(evento, causa);
                livro.lancar(new LivroDeLancamentos.NovoLancamento(saque.usuarioId(), TipoLancamento.SAQUE_ESTORNO,
                        saque.valor(), ORIGEM, saque.id(), null), causa);
            });
        }
        return saque;
    }

    @Transactional(readOnly = true)
    public List<Saque> doUsuario(UUID usuarioId) {
        return saques.findByUsuarioIdOrderBySolicitadoEmDesc(usuarioId);
    }
}
