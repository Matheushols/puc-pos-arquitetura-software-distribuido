package br.pucminas.pulso.matriculas.api;

import br.pucminas.pulso.matriculas.api.dto.AlunoRequest;
import br.pucminas.pulso.matriculas.api.dto.AlunoResponse;
import br.pucminas.pulso.matriculas.api.dto.PlanoRequest;
import br.pucminas.pulso.matriculas.api.dto.PlanoResponse;
import br.pucminas.pulso.matriculas.api.dto.UnidadeRequest;
import br.pucminas.pulso.matriculas.api.dto.UnidadeResponse;
import br.pucminas.pulso.matriculas.negocio.ServicoCadastro;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.util.List;

/** RF01 and RF02: units, plans and students. */
@RestController
@RequestMapping("/api/v1")
public class CadastroController {

    private static final String FUSO_PADRAO = "America/Sao_Paulo";

    private final ServicoCadastro cadastro;

    public CadastroController(ServicoCadastro cadastro) {
        this.cadastro = cadastro;
    }

    @PostMapping("/alunos")
    ResponseEntity<AlunoResponse> cadastrarAluno(@Valid @RequestBody AlunoRequest pedido) {
        AlunoResponse aluno = AlunoResponse.de(cadastro.cadastrarAluno(pedido.nome(), pedido.cpf(), pedido.email(),
                pedido.telefone(), pedido.nascimento()));
        return ResponseEntity.created(URI.create("/api/v1/alunos/" + aluno.id())).body(aluno);
    }

    @GetMapping("/alunos/{id}")
    AlunoResponse buscarAluno(@PathVariable Long id) {
        return AlunoResponse.de(cadastro.buscarAluno(id));
    }

    @PostMapping("/unidades")
    ResponseEntity<UnidadeResponse> cadastrarUnidade(@Valid @RequestBody UnidadeRequest pedido) {
        String fuso = pedido.fusoHorario() == null ? FUSO_PADRAO : pedido.fusoHorario();
        UnidadeResponse unidade = UnidadeResponse.de(cadastro.cadastrarUnidade(pedido.nome(), pedido.cidade(), fuso));
        return ResponseEntity.created(URI.create("/api/v1/unidades/" + unidade.id())).body(unidade);
    }

    @GetMapping("/unidades")
    List<UnidadeResponse> listarUnidades() {
        return cadastro.listarUnidades().stream().map(UnidadeResponse::de).toList();
    }

    @PostMapping("/planos")
    ResponseEntity<PlanoResponse> cadastrarPlano(@Valid @RequestBody PlanoRequest pedido) {
        PlanoResponse plano = PlanoResponse.de(cadastro.cadastrarPlano(pedido.nome(), pedido.valorMensal(),
                pedido.mesesFidelidade(), pedido.abrangencia(), pedido.faixaHorario(), pedido.unidadeIds()));
        return ResponseEntity.created(URI.create("/api/v1/planos/" + plano.id())).body(plano);
    }

    @GetMapping("/planos")
    List<PlanoResponse> listarPlanos() {
        return cadastro.listarPlanos().stream().map(PlanoResponse::de).toList();
    }
}
