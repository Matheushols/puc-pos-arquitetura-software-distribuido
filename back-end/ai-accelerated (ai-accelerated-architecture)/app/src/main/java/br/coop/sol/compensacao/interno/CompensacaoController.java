package br.coop.sol.compensacao.interno;

import br.coop.sol.compensacao.Demonstrativo;
import br.coop.sol.compensacao.FechamentoDaCompensacao;
import br.coop.sol.compensacao.ResumoDoFechamento;
import br.coop.sol.plataforma.cifra.Cifrador;
import br.coop.sol.plataforma.erros.RegraViolada;
import br.coop.sol.plataforma.seguranca.UsuarioDoSol;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.YearMonth;

@Tag(name = "Compensação e cobrança")
@RestController
@RequestMapping("/api")
class CompensacaoController {

    private final FechamentoDaCompensacao fechamento;
    private final Cifrador cifrador;
    private final ObjectMapper json;

    CompensacaoController(FechamentoDaCompensacao fechamento, Cifrador cifrador, ObjectMapper json) {
        this.fechamento = fechamento;
        this.cifrador = cifrador;
        this.json = json;
    }

    record AvisoDePagamento(String idExterno, String situacao) {
    }

    @Operation(summary = "Importa o relatório da distribuidora e calcula os demonstrativos (UC05 e UC06)")
    @PostMapping(path = "/compensacao/importar", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    ResumoDoFechamento importar(@RequestParam MultipartFile arquivo) throws IOException {
        return fechamento.importar(new String(arquivo.getBytes(), StandardCharsets.UTF_8));
    }

    @Operation(summary = "Mostra o resumo de um fechamento")
    @GetMapping("/compensacao/{distribuidora}/{mes}")
    ResumoDoFechamento resumo(@PathVariable String distribuidora, @PathVariable YearMonth mes) {
        return fechamento.resumo(distribuidora, mes);
    }

    @Operation(summary = "Aprova o fechamento e emite as cobranças (UC07)")
    @PostMapping("/compensacao/{distribuidora}/{mes}/aprovacao")
    ResumoDoFechamento aprovar(@PathVariable String distribuidora, @PathVariable YearMonth mes) {
        return fechamento.aprovar(distribuidora, mes);
    }

    @Operation(summary = "Demonstrativo de economia de uma unidade. O próprio assinante ou o operador")
    @GetMapping("/demonstrativos/{numeroUc}/{mes}")
    Demonstrativo demonstrativo(@PathVariable String numeroUc, @PathVariable YearMonth mes,
                                @AuthenticationPrincipal UsuarioDoSol usuario) {
        if (!usuario.podeVerUnidade(numeroUc)) {
            throw RegraViolada.proibida("Este demonstrativo é de outro assinante.");
        }
        return fechamento.demonstrativo(numeroUc, mes);
    }

    @Operation(summary = "Aviso de pagamento do gateway, assinado com HMAC-SHA256 do corpo em X-Assinatura")
    @SecurityRequirements
    @PostMapping("/pagamentos/avisos")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void avisar(@RequestBody String corpo, @RequestHeader(name = "X-Assinatura", required = false) String assinatura) {
        if (!cifrador.avisoAutentico(corpo, assinatura)) {
            throw RegraViolada.proibida("Assinatura do aviso inválida.");
        }
        AvisoDePagamento aviso = ler(corpo);
        if ("PAGO".equals(aviso.situacao())) {
            fechamento.registrarPagamento(aviso.idExterno());
        }
    }

    private AvisoDePagamento ler(String corpo) {
        try {
            return json.readValue(corpo, AvisoDePagamento.class);
        } catch (JsonProcessingException erro) {
            throw RegraViolada.invalida("formato-invalido", "O aviso não é um JSON válido.");
        }
    }
}
