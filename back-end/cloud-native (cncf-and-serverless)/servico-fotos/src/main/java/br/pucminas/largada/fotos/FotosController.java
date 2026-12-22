package br.pucminas.largada.fotos;

import br.pucminas.largada.plataforma.erros.Problema;
import br.pucminas.largada.plataforma.seguranca.Canal;
import br.pucminas.largada.plataforma.seguranca.ExigeCanal;
import com.fasterxml.jackson.databind.JsonNode;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@Tag(name = "Fotos", description = "Lotes de fotos do fotógrafo e busca das fotos pelo número de peito.")
@RestController
class FotosController {

    private static final Logger LOG = LoggerFactory.getLogger(FotosController.class);

    private final Fotos fotos;

    FotosController(Fotos fotos) {
        this.fotos = fotos;
    }

    record PedidoDeLote(@NotNull UUID provaId, @Positive @Max(500) int quantidade) {
    }

    @PostMapping("/api/fotos/lotes")
    @ResponseStatus(HttpStatus.CREATED)
    @ExigeCanal(Canal.FOTOGRAFO)
    List<Fotos.Envio> abrirLote(@Valid @RequestBody PedidoDeLote pedido) {
        return fotos.abrirLote(pedido.provaId(), pedido.quantidade());
    }

    record Confirmacao(@NotEmpty @Size(max = 500) List<UUID> ids) {
    }

    record Confirmadas(int recebidas) {
    }

    @PostMapping("/api/fotos/confirmacoes")
    @ExigeCanal(Canal.FOTOGRAFO)
    Confirmadas confirmar(@Valid @RequestBody Confirmacao confirmacao) {
        return new Confirmadas(fotos.confirmar(confirmacao.ids()));
    }

    @GetMapping("/api/fotos")
    List<Fotos.Encontrada> buscar(@RequestParam UUID provaId, @RequestParam int numero) {
        return fotos.doNumero(provaId, numero);
    }

    @GetMapping("/api/fotos/provas/{provaId}/situacao")
    @ExigeCanal(Canal.FOTOGRAFO)
    Map<String, Object> situacao(@PathVariable UUID provaId) {
        return fotos.situacao(provaId);
    }

    @DeleteMapping("/api/fotos/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @ExigeCanal(Canal.ORGANIZADOR)
    void remover(@PathVariable UUID id) {
        if (!fotos.remover(id)) {
            throw Problema.naoEncontrado("Foto não encontrada.");
        }
    }

    /** The dead letter sink of the trigger: the broker posts here the event it gave up on. Internal only. */
    @PostMapping("/interno/fotos/falhas")
    @ResponseStatus(HttpStatus.ACCEPTED)
    void falhou(@RequestBody JsonNode evento, @RequestHeader(value = "ce-id", required = false) String id) {
        UUID fotoId = UUID.fromString(evento.path("fotoId").asText());
        LOG.warn("Foto {} sem leitura depois das novas tentativas (evento {})", fotoId, id);
        fotos.marcarParaRevisao(fotoId);
    }
}
