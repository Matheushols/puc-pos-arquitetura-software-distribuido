package br.pucminas.largada.resultados.aplicacao;

import br.pucminas.largada.cronometragem.dados.BancoDaCronometragem;
import br.pucminas.largada.cronometragem.dados.Participante;
import br.pucminas.largada.cronometragem.dados.ProvaCronometrada;
import br.pucminas.largada.cronometragem.regras.StatusResultado;
import br.pucminas.largada.plataforma.erros.Problema;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

/** RN08 and RN09: the review of the organizer and the official result. */
@Service
public class Resultados {

    private final BancoDaCronometragem banco;
    private final Classificacao classificacao;
    private final JdbcTemplate jdbc;
    private final TransactionTemplate transacao;
    private final Clock relogio;

    Resultados(BancoDaCronometragem banco, Classificacao classificacao, JdbcTemplate jdbc, TransactionTemplate transacao,
               Clock relogio) {
        this.banco = banco;
        this.classificacao = classificacao;
        this.jdbc = jdbc;
        this.transacao = transacao;
        this.relogio = relogio;
    }

    public ProvaCronometrada prova(UUID id) {
        return banco.prova(id).orElseThrow(() -> Problema.naoEncontrado("Prova não encontrada."));
    }

    public Participante participante(UUID provaId, int numeroPeito) {
        return banco.participantePorPeito(provaId, numeroPeito)
                .orElseThrow(() -> Problema.naoEncontrado("Número de peito não encontrado nesta prova."));
    }

    /** RN06: the gun of the timer. Passages before it were warm-up, and every time is computed again. */
    public void registrarTiro(UUID provaId, Instant tiro) {
        transacao.executeWithoutResult(estado -> {
            ProvaCronometrada prova = aberta(provaId);
            banco.registrarTiro(provaId, tiro);
            banco.apagarPassagensAntesDe(provaId, tiro);
            banco.recalcular(banco.prova(provaId).orElseThrow(), banco.inscricoesDaProva(prova.id()));
        });
    }

    public enum Decisao {
        ACEITAR, DESCLASSIFICAR
    }

    /** RN08: only the organizer decides about a runner who skipped a checkpoint. */
    public void revisar(UUID provaId, int numeroPeito, Decisao decisao) {
        transacao.executeWithoutResult(estado -> {
            ProvaCronometrada prova = aberta(provaId);
            Participante participante = participante(provaId, numeroPeito);
            StatusResultado atual = jdbc.queryForList("SELECT status FROM resultado WHERE inscricao_id = ?", String.class,
                    participante.inscricaoId()).stream().findFirst().map(StatusResultado::valueOf).orElse(null);
            if (atual != StatusResultado.VERIFICAR) {
                throw Problema.conflito("sem-revisao-pendente", "Este corredor não está em verificação.");
            }
            if (decisao == Decisao.ACEITAR) {
                jdbc.update("UPDATE resultado SET decisao = 'ACEITO' WHERE inscricao_id = ?", participante.inscricaoId());
                banco.recalcular(prova, java.util.List.of(participante.inscricaoId()));
            } else {
                jdbc.update("""
                        UPDATE resultado SET decisao = 'DESCLASSIFICADO', status = 'DESCLASSIFICADO' WHERE inscricao_id = ?""",
                        participante.inscricaoId());
            }
        });
    }

    /**
     * RN09: freezes the positions and asks for one certificate per official result, in the same transaction. The
     * certificates leave through the outbox, so a broker that is down only delays them.
     */
    public int oficializar(UUID provaId) {
        return transacao.execute(estado -> {
            aberta(provaId);
            banco.oficializar(provaId, relogio.instant());
            classificacao.congelar(provaId);
            return jdbc.update("""
                    INSERT INTO certificado_pendente (inscricao_id)
                    SELECT inscricao_id FROM resultado WHERE prova_id = ? AND status = 'OFICIAL'
                    ON CONFLICT DO NOTHING""", provaId);
        });
    }

    private ProvaCronometrada aberta(UUID provaId) {
        ProvaCronometrada prova = banco.travarProva(provaId)
                .orElseThrow(() -> Problema.naoEncontrado("Prova não encontrada."));
        if (prova.oficializada()) {
            throw Problema.conflito("resultado-oficial", "O resultado desta prova já é oficial.");
        }
        return prova;
    }
}
