package br.pucminas.pulso.financeiro.negocio;

import br.pucminas.pulso.financeiro.dominio.BloqueioFinanceiro;
import br.pucminas.pulso.financeiro.dominio.Mensalidade;
import br.pucminas.pulso.financeiro.dominio.StatusMensalidade;
import br.pucminas.pulso.financeiro.persistencia.BloqueioRepository;
import br.pucminas.pulso.financeiro.persistencia.MensalidadeRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.util.EnumSet;
import java.util.List;

/** RN19 and RN20: blocks from the 6th day late and unblocks as soon as the last late fee is paid. */
@Service
public class ServicoBloqueio {

    private static final EnumSet<StatusMensalidade> EM_ABERTO = EnumSet.of(StatusMensalidade.ABERTA,
            StatusMensalidade.ATRASADA);

    private final MensalidadeRepository mensalidades;
    private final BloqueioRepository bloqueios;
    private final int diasTolerancia;

    public ServicoBloqueio(MensalidadeRepository mensalidades, BloqueioRepository bloqueios,
                           @Value("${pulso.financeiro.dias-tolerancia-bloqueio}") int diasTolerancia) {
        this.mensalidades = mensalidades;
        this.bloqueios = bloqueios;
        this.diasTolerancia = diasTolerancia;
    }

    /** Daily job: marks late fees and opens a block for whoever passed the tolerance on any fee. */
    @Transactional
    public void avaliarAtrasos(LocalDate hoje, Instant agora) {
        for (Mensalidade mensalidade : mensalidades.findByStatusIn(EM_ABERTO)) {
            mensalidade.atualizarAtraso(hoje);
            if (passouDaTolerancia(mensalidade, hoje) && bloqueios.findByAlunoIdAndFimIsNull(mensalidade.getAlunoId()).isEmpty()) {
                bloqueios.saveAndFlush(new BloqueioFinanceiro(mensalidade.getAlunoId(), mensalidade.getId(), agora));
            }
        }
    }

    /**
     * RN20: runs in the payment's transaction, so the next turnstile question already sees the student unblocked.
     * The block stays while any fee is past the tolerance, the same criterion that opens it.
     */
    @Transactional
    public void desbloquearSeQuitado(Long alunoId, LocalDate hoje, Instant agora) {
        List<Mensalidade> emAberto = mensalidades.findByAlunoIdAndStatusIn(alunoId, EM_ABERTO);
        boolean aindaDeve = emAberto.stream().anyMatch(m -> passouDaTolerancia(m, hoje));
        if (!aindaDeve) {
            bloqueios.findByAlunoIdAndFimIsNull(alunoId).ifPresent(bloqueio -> bloqueio.encerrar(agora));
        }
    }

    private boolean passouDaTolerancia(Mensalidade mensalidade, LocalDate hoje) {
        return mensalidade.emAberto() && mensalidade.diasDeAtraso(hoje) > diasTolerancia;
    }
}
