package br.pucminas.bloco.adaptadores.entrada.rest;

import br.pucminas.bloco.casosdeuso.cadastro.CadastrarUnidades;
import br.pucminas.bloco.casosdeuso.cadastro.ConsultarUnidades;
import br.pucminas.bloco.casosdeuso.cadastro.NovaUnidade;
import br.pucminas.bloco.casosdeuso.cadastro.PedidoCadastro;
import br.pucminas.bloco.casosdeuso.cadastro.PedidoConsultaUnidades;
import br.pucminas.bloco.casosdeuso.comum.Solicitante;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** RF01. The caller ({@link Solicitante}) comes from the authentication; the use case checks the permission. */
@RestController
@RequestMapping("/api/v1/condominios/{condominio}/unidades")
public class UnidadeController {

    record UnidadeInformada(String identificacao, String fracao) {
    }

    record CadastroInformado(String nome, String cidade, List<UnidadeInformada> unidades) {
    }

    private final CadastrarUnidades cadastrarUnidades;
    private final ConsultarUnidades consultarUnidades;

    public UnidadeController(CadastrarUnidades cadastrarUnidades, ConsultarUnidades consultarUnidades) {
        this.cadastrarUnidades = cadastrarUnidades;
        this.consultarUnidades = consultarUnidades;
    }

    @PostMapping
    public ResponseEntity<?> cadastrar(Solicitante solicitante, @PathVariable String condominio,
                                       @RequestBody CadastroInformado corpo) {
        if (corpo.unidades() == null || corpo.unidades().isEmpty()) {
            throw new Entradas.EntradaInvalida("informe as unidades");
        }
        List<NovaUnidade> unidades = corpo.unidades().stream()
                .map(u -> new NovaUnidade(u.identificacao(), Entradas.fracao(u.fracao()))).toList();
        var apresentador = ApresentadorUnidadesJson.paraCadastro();
        cadastrarUnidades.executar(new PedidoCadastro(solicitante, Entradas.condominio(condominio), corpo.nome(),
                corpo.cidade(), unidades), apresentador);
        return apresentador.resposta();
    }

    @GetMapping
    public ResponseEntity<?> listar(Solicitante solicitante, @PathVariable String condominio) {
        var apresentador = ApresentadorUnidadesJson.paraConsulta();
        consultarUnidades.executar(new PedidoConsultaUnidades(solicitante, Entradas.condominio(condominio)),
                apresentador);
        return apresentador.resposta();
    }
}
