package br.pucminas.chave.financeiro.aplicacao;

import br.pucminas.chave.comum.Notificador;
import br.pucminas.chave.financeiro.dominio.Cobranca;
import br.pucminas.chave.financeiro.dominio.Cobrancas;
import br.pucminas.chave.financeiro.dominio.ContratosFinanceiros;
import br.pucminas.chave.financeiro.dominio.eventos.CobrancaGerada;
import br.pucminas.chave.linguagem.financeiro.CaucaoAcertada;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/** E-mails about money: each new charge to the tenant, the settlement to both parties. */
@Component
class AvisosFinanceiros {

    private final ContratosFinanceiros contratos;
    private final Cobrancas cobrancas;
    private final Notificador notificador;

    AvisosFinanceiros(ContratosFinanceiros contratos, Cobrancas cobrancas, Notificador notificador) {
        this.contratos = contratos;
        this.cobrancas = cobrancas;
        this.notificador = notificador;
    }

    /** A charge created and compensated in the same settlement is not news to the tenant. */
    @ApplicationModuleListener
    void cobrancaGerada(CobrancaGerada evento) {
        if (cobrancas.porId(evento.cobrancaId()).filter(Cobranca::emAberto).isEmpty()) return;
        contratos.porId(evento.contratoId()).ifPresent(contrato -> notificador.enviar(contrato.inquilino(),
                "Nova cobrança: " + evento.descricao(), evento.descricao() + ": " + evento.valor().formatado()
                        + ", com vencimento em " + evento.vencimento() + "."));
    }

    @ApplicationModuleListener
    void caucaoAcertada(CaucaoAcertada evento) {
        String texto = "O acerto da caução foi feito em " + evento.data() + ". Débitos: "
                + evento.debitos().formatado() + ". Devolvido ao inquilino: " + evento.devolvido().formatado()
                + ". Cobrado do inquilino: " + evento.cobrado().formatado() + ".";
        contratos.porId(evento.contratoId()).ifPresent(contrato -> {
            notificador.enviar(contrato.proprietario(), "Acerto da caução", texto);
            notificador.enviar(contrato.inquilino(), "Acerto da caução", texto);
        });
    }
}
