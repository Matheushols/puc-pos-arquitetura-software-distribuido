package br.pucminas.chave.financeiro.aplicacao;

import br.pucminas.chave.comum.Dinheiro;
import br.pucminas.chave.comum.NaoEncontrado;
import br.pucminas.chave.financeiro.dominio.Cobranca;
import br.pucminas.chave.financeiro.dominio.CobrancaId;
import br.pucminas.chave.financeiro.dominio.Cobrancas;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

/** RF08: a payment reported by the provider, already translated by the anticorruption layer. */
@Service
public class Recebimentos {

    private final Cobrancas cobrancas;
    private final ApplicationEventPublisher eventos;

    Recebimentos(Cobrancas cobrancas, ApplicationEventPublisher eventos) {
        this.cobrancas = cobrancas;
        this.eventos = eventos;
    }

    @Transactional
    public void registrarPagamento(CobrancaId id, LocalDate data, Dinheiro valor) {
        Cobranca cobranca = cobrancas.porId(id).orElseThrow(() -> new NaoEncontrado("Cobrança", id));
        var pagamento = cobranca.registrarPagamento(data, valor);
        cobrancas.salvar(cobranca);
        eventos.publishEvent(pagamento);
    }
}
