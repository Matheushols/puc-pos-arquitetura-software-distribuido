package br.pucminas.volta.antifraude.dominio;

import br.pucminas.volta.antifraude.dominio.regras.CompraMuitoAcimaDaMedia;
import br.pucminas.volta.antifraude.dominio.regras.MuitasComprasEmUmaHora;
import br.pucminas.volta.antifraude.dominio.regras.PrimeiraCompraAlta;
import br.pucminas.volta.antifraude.dominio.regras.RegraFraude;
import br.pucminas.volta.eventos.antifraude.Resultado;

import java.util.List;
import java.util.Optional;

/** RN08: any rule that fires makes the purchase SUSPEITA. */
public class AvaliadorDeFraude {

    private final List<RegraFraude> regras;

    public AvaliadorDeFraude(List<RegraFraude> regras) {
        this.regras = List.copyOf(regras);
    }

    public static AvaliadorDeFraude padrao() {
        return new AvaliadorDeFraude(List.of(new MuitasComprasEmUmaHora(), new PrimeiraCompraAlta(),
                new CompraMuitoAcimaDaMedia()));
    }

    public record Veredito(Resultado resultado, List<String> regrasDisparadas) {
    }

    public Veredito avaliar(CompraEmAvaliacao compra, Historico historico) {
        List<String> disparadas = regras.stream()
                .map(regra -> regra.avaliar(compra, historico))
                .flatMap(Optional::stream)
                .toList();
        return new Veredito(disparadas.isEmpty() ? Resultado.APROVADA : Resultado.SUSPEITA, disparadas);
    }
}
