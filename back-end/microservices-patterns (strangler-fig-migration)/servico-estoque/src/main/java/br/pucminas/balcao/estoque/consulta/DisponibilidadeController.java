package br.pucminas.balcao.estoque.consulta;

import br.pucminas.balcao.estoque.consulta.DiretorioDeLojas.Loja;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** RF02: the nearest stores that have the product, from the query side only. */
@RestController
@RequestMapping("/api/disponibilidade/{sku}")
class DisponibilidadeController {

    private final ModeloDeLeitura modelo;
    private final DiretorioDeLojas lojas;
    private final AtrasoDoCdc atraso;
    private final double raioKm;

    DisponibilidadeController(ModeloDeLeitura modelo, DiretorioDeLojas lojas, AtrasoDoCdc atraso,
                              @Value("${balcao.raio-km}") double raioKm) {
        this.modelo = modelo;
        this.lojas = lojas;
        this.atraso = atraso;
        this.raioKm = raioKm;
    }

    /** With {@code consulteALoja} the quantity is not sent: the news from the tills are too old for a promise. */
    record Disponibilidade(String sku, boolean consulteALoja, List<NaLoja> lojas) {
    }

    record NaLoja(int lojaId, String nome, double distanciaKm, Integer disponivel) {
    }

    @GetMapping(params = {"lat", "lon"})
    Disponibilidade pertoDe(@PathVariable String sku, @RequestParam double lat, @RequestParam double lon) {
        if (Math.abs(lat) > 90 || Math.abs(lon) > 180 || Double.isNaN(lat) || Double.isNaN(lon)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Localização inválida.");
        }
        return emVoltaDe(sku, lat, lon);
    }

    /** The same question from a store: the store itself comes first, at distance zero. */
    @GetMapping(params = "lojaId")
    Disponibilidade pertoDaLoja(@PathVariable String sku, @RequestParam int lojaId) {
        Loja origem = lojas.todas().get(lojaId);
        if (origem == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Loja desconhecida.");
        }
        return emVoltaDe(sku, origem.latitude(), origem.longitude());
    }

    private Disponibilidade emVoltaDe(String sku, double lat, double lon) {
        boolean consulteALoja = atraso.excedido();
        Map<Integer, Loja> diretorio = lojas.todas();
        List<NaLoja> proximas = modelo.doProduto(sku).stream()
                .filter(saldo -> saldo.quantidade() > 0)
                .map(saldo -> naLoja(diretorio.get(saldo.lojaId()), lat, lon, consulteALoja ? null : saldo.quantidade()))
                .filter(Objects::nonNull)
                .filter(loja -> loja.distanciaKm() <= raioKm)
                .sorted(Comparator.comparingDouble(NaLoja::distanciaKm))
                .toList();
        return new Disponibilidade(sku, consulteALoja, proximas);
    }

    private static NaLoja naLoja(Loja loja, double lat, double lon, Integer disponivel) {
        return loja == null ? null : new NaLoja(loja.id(), loja.nome(),
                Distancia.km(lat, lon, loja.latitude(), loja.longitude()), disponivel);
    }
}
