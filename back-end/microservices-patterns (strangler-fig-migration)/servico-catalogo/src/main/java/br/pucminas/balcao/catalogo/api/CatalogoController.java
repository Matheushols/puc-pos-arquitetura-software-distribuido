package br.pucminas.balcao.catalogo.api;

import br.pucminas.balcao.catalogo.busca.IndiceDeProdutos;
import br.pucminas.balcao.catalogo.busca.IndiceDeProdutos.Pagina;
import br.pucminas.balcao.catalogo.busca.Produto;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@RestController
@RequestMapping("/api")
class CatalogoController {

    private final IndiceDeProdutos indice;

    CatalogoController(IndiceDeProdutos indice) {
        this.indice = indice;
    }

    @GetMapping("/busca")
    Pagina buscar(@RequestParam @Size(min = 2, max = 100) String q,
                  @RequestParam(defaultValue = "0") @Min(0) @Max(100) int pagina,
                  @RequestParam(defaultValue = "20") @Min(1) @Max(50) int tamanho) {
        return indice.buscar(q, pagina, tamanho);
    }

    @GetMapping("/produtos/{sku}")
    Produto produto(@PathVariable String sku) {
        return indice.porSku(sku)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Produto não encontrado."));
    }

    /** For the BFF: the products of an order in one request. */
    @GetMapping(value = "/produtos", params = "skus")
    List<Produto> produtos(@RequestParam @NotEmpty @Size(max = 50) List<String> skus) {
        return indice.porSku(skus);
    }
}
