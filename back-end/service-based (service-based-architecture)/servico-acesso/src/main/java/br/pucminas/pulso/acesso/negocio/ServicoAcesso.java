package br.pucminas.pulso.acesso.negocio;

import br.pucminas.pulso.acesso.dominio.Catraca;
import br.pucminas.pulso.acesso.dominio.Decisao;
import br.pucminas.pulso.acesso.dominio.DecisorAcesso;
import br.pucminas.pulso.acesso.dominio.ModoDecisao;
import br.pucminas.pulso.acesso.dominio.Passagem;
import br.pucminas.pulso.acesso.dominio.SituacaoAcesso;
import br.pucminas.pulso.acesso.persistencia.PassagemRepository;
import br.pucminas.pulso.acesso.persistencia.SituacaoAcessoRepository;
import br.pucminas.pulso.acesso.persistencia.TravaPorAluno;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.ZonedDateTime;
import java.util.Optional;

/**
 * RF10: answers the turnstile with one read of vw_situacao_acesso and one insert, without calling any other
 * service. If Aulas or even Financeiro are down, the decision still works (section 6.1).
 */
@Service
public class ServicoAcesso {

    private final ServicoCatracas catracas;
    private final SituacaoAcessoRepository situacoes;
    private final PassagemRepository passagens;
    private final TravaPorAluno trava;
    private final DecisorAcesso decisor;
    private final Clock relogio;

    public ServicoAcesso(ServicoCatracas catracas, SituacaoAcessoRepository situacoes, PassagemRepository passagens,
                         TravaPorAluno trava, DecisorAcesso decisor, Clock relogio) {
        this.catracas = catracas;
        this.situacoes = situacoes;
        this.passagens = passagens;
        this.trava = trava;
        this.decisor = decisor;
        this.relogio = relogio;
    }

    /** RN15: every attempt is recorded, including unknown cards and denials. */
    @Transactional
    public ResultadoVerificacao verificar(String carteirinha, String identificadorCatraca, String catracaDaChave) {
        Catraca catraca = catracas.autorizada(identificadorCatraca, catracaDaChave);
        Optional<SituacaoAcesso> aluno = situacoes.porCarteirinha(carteirinha);
        aluno.ifPresent(situacao -> trava.travar(situacao.alunoId()));
        Instant agora = relogio.instant();
        ZonedDateTime agoraNaUnidade = agora.atZone(situacoes.fusoDaUnidade(catraca.getUnidadeId()));
        Optional<Instant> ultimaLiberada = aluno.flatMap(situacao -> passagens.ultimaLiberada(situacao.alunoId()));
        Decisao decisao = decisor.decidir(aluno, catraca.getUnidadeId(), agoraNaUnidade, ultimaLiberada);
        passagens.save(new Passagem(catraca.getId(), aluno.map(SituacaoAcesso::alunoId).orElse(null), agora,
                decisao.liberar(), decisao.motivo(), ModoDecisao.ONLINE));
        return new ResultadoVerificacao(decisao, aluno);
    }
}
