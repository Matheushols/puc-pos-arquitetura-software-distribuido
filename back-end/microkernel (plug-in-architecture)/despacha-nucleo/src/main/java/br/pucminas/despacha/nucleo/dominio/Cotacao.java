package br.pucminas.despacha.nucleo.dominio;

import br.pucminas.despacha.spi.Local;
import br.pucminas.despacha.spi.Pacote;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

public record Cotacao(Long id, long lojaId, Local origem, Local destino, Pacote pacote, BigDecimal pesoCubadoKg,
                      BigDecimal valorPedido, Instant criadaEm, Instant expiraEm, List<OpcaoFrete> opcoes,
                      List<ResultadoPlugin> resultados) {

    public Cotacao {
        opcoes = List.copyOf(opcoes);
        resultados = List.copyOf(resultados);
    }

    /** RN17: a quote is valid for a limited time; after that no shipment can come from it. */
    public boolean expiradaEm(Instant agora) {
        return !agora.isBefore(expiraEm);
    }

    public Optional<OpcaoFrete> opcao(long opcaoId) {
        return opcoes.stream().filter(opcao -> opcao.id() != null && opcao.id() == opcaoId).findFirst();
    }

    /** Generic warnings about plugins left out of this quote, without technical details (RN09). */
    public List<String> avisos() {
        return resultados.stream().filter(resultado -> resultado.status().geraAviso()).map(ResultadoPlugin::motivo).toList();
    }
}
