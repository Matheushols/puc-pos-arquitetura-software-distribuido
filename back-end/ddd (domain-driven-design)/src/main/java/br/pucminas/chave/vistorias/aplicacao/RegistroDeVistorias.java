package br.pucminas.chave.vistorias.aplicacao;

import br.pucminas.chave.comum.AcessoNegado;
import br.pucminas.chave.comum.ContratoId;
import br.pucminas.chave.comum.Dinheiro;
import br.pucminas.chave.comum.NaoEncontrado;
import br.pucminas.chave.comum.PessoaId;
import br.pucminas.chave.vistorias.dominio.Ambiente;
import br.pucminas.chave.vistorias.dominio.EstadoItem;
import br.pucminas.chave.vistorias.dominio.Reparo;
import br.pucminas.chave.vistorias.dominio.ReparoId;
import br.pucminas.chave.vistorias.dominio.TipoVistoria;
import br.pucminas.chave.vistorias.dominio.Vistoria;
import br.pucminas.chave.vistorias.dominio.VistoriaId;
import br.pucminas.chave.vistorias.dominio.Vistorias;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.List;

/** RF06 and RF12. */
@Service
public class RegistroDeVistorias {

    private final Vistorias vistorias;
    private final ApplicationEventPublisher eventos;
    private final Clock relogio;

    RegistroDeVistorias(Vistorias vistorias, ApplicationEventPublisher eventos, Clock relogio) {
        this.vistorias = vistorias;
        this.eventos = eventos;
        this.relogio = relogio;
    }

    @Transactional
    public Reparo apontarReparo(VistoriaId id, String ambiente, String item, EstadoItem estado, String descricao,
                                Dinheiro orcamento) {
        Vistoria saida = vistoria(id);
        Vistoria entrada = vistorias.doContrato(saida.contratoId(), TipoVistoria.ENTRADA).orElse(null);
        Reparo reparo = saida.apontarReparo(entrada, ambiente, item, estado, descricao, orcamento, agora());
        vistorias.salvar(saida);
        return reparo;
    }

    @Transactional
    public Vistoria concluir(VistoriaId id, List<Ambiente> ambientes, String vistoriador) {
        Vistoria vistoria = vistoria(id);
        Vistoria entrada = vistoria.tipo() == TipoVistoria.SAIDA
                ? vistorias.doContrato(vistoria.contratoId(), TipoVistoria.ENTRADA).orElse(null) : null;
        var concluida = vistoria.concluir(ambientes, vistoriador, entrada, agora());
        vistorias.salvar(vistoria);
        concluida.ifPresent(eventos::publishEvent);
        return vistoria;
    }

    @Transactional
    public Vistoria contestar(VistoriaId id, ReparoId reparoId, PessoaId solicitante) {
        Vistoria vistoria = vistoria(id);
        vistoria.contestar(reparoId, solicitante, agora());
        vistorias.salvar(vistoria);
        return vistoria;
    }

    @Transactional
    public Vistoria resolverContestacao(VistoriaId id, ReparoId reparoId, boolean mantido) {
        Vistoria vistoria = vistoria(id);
        var mantidoAposAcerto = vistoria.resolverContestacao(reparoId, mantido);
        vistorias.salvar(vistoria);
        mantidoAposAcerto.ifPresent(eventos::publishEvent);
        return vistoria;
    }

    /** The tenant sees the inspections of the lease; the staff see any. */
    @Transactional(readOnly = true)
    public List<Vistoria> doContrato(ContratoId contratoId, PessoaId solicitante, boolean equipe) {
        List<Vistoria> doContrato = vistorias.doContrato(contratoId);
        if (!equipe && doContrato.stream().anyMatch(v -> !v.inquilino().equals(solicitante))) {
            throw new AcessoNegado("Só o inquilino e a equipe veem as vistorias");
        }
        return doContrato;
    }

    @Transactional(readOnly = true)
    public Vistoria consultar(VistoriaId id, PessoaId solicitante, boolean equipe) {
        Vistoria vistoria = vistoria(id);
        if (!equipe && !vistoria.inquilino().equals(solicitante)) {
            throw new AcessoNegado("Só o inquilino e a equipe veem a vistoria");
        }
        return vistoria;
    }

    private Vistoria vistoria(VistoriaId id) {
        return vistorias.porId(id).orElseThrow(() -> new NaoEncontrado("Vistoria", id));
    }

    private Instant agora() {
        return relogio.instant();
    }
}
