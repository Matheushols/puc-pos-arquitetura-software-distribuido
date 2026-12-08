package br.pucminas.pulso.acesso.negocio;

import br.pucminas.pulso.acesso.dominio.Catraca;
import br.pucminas.pulso.acesso.dominio.SituacaoAcesso;
import br.pucminas.pulso.acesso.persistencia.PassagemOfflineRepository;
import br.pucminas.pulso.acesso.persistencia.SituacaoAcessoRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.List;

/** RF11 and RN14: the list a turnstile downloads every 5 minutes, and the passes it sends back after being offline. */
@Service
public class ServicoListaLocal {

    private final ServicoCatracas catracas;
    private final SituacaoAcessoRepository situacoes;
    private final PassagemOfflineRepository offline;
    private final Clock relogio;

    public ServicoListaLocal(ServicoCatracas catracas, SituacaoAcessoRepository situacoes,
                             PassagemOfflineRepository offline, Clock relogio) {
        this.catracas = catracas;
        this.situacoes = situacoes;
        this.offline = offline;
        this.relogio = relogio;
    }

    /** Students active, allowed in the unit and not blocked. The time range goes along: the turnstile checks it locally. */
    @Transactional
    public ListaLocal gerar(String identificadorCatraca, String catracaDaChave) {
        Catraca catraca = catracas.autorizada(identificadorCatraca, catracaDaChave);
        Instant agora = relogio.instant();
        catraca.registrarDownloadDaLista(agora);
        return new ListaLocal(catraca.getIdentificador(), catraca.getUnidadeId(), agora,
                situacoes.liberadosNaUnidade(catraca.getUnidadeId()));
    }

    /** Returns how many passes were new. Unknown cards are recorded without a student; future ones are ignored. */
    @Transactional
    public int receberOffline(String identificadorCatraca, String catracaDaChave, List<PassagemOffline> recebidas) {
        Catraca catraca = catracas.autorizada(identificadorCatraca, catracaDaChave);
        Instant agora = relogio.instant();
        int novas = 0;
        for (PassagemOffline passagem : recebidas) {
            if (passagem.ocorridaEm().isAfter(agora)) {
                continue; // a pass from the future is a turnstile clock error, never evidence of entry
            }
            Long alunoId = situacoes.porCarteirinha(passagem.carteirinha()).map(SituacaoAcesso::alunoId).orElse(null);
            if (offline.registrar(catraca.getId(), alunoId, passagem.ocorridaEm(), passagem.liberada(), passagem.motivo())) {
                novas++;
            }
        }
        return novas;
    }
}
