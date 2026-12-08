package br.pucminas.volta.carteira.api;

import br.pucminas.volta.carteira.aplicacao.CadastroDeUsuarios;
import br.pucminas.volta.carteira.aplicacao.ConsultaDeSaldo;
import br.pucminas.volta.carteira.dominio.Lancamento;
import br.pucminas.volta.carteira.dominio.TipoLancamento;
import br.pucminas.volta.carteira.dominio.Usuario;
import br.pucminas.volta.carteira.persistencia.LancamentoRepository;
import br.pucminas.volta.carteira.persistencia.UsuarioRepository;
import br.pucminas.volta.carteira.aplicacao.RecursoNaoEncontradoException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** RF01 and RF07. */
@RestController
@RequestMapping("/api/v1/usuarios")
public class UsuarioController {

    private final CadastroDeUsuarios cadastro;
    private final ConsultaDeSaldo saldos;
    private final UsuarioRepository usuarios;
    private final LancamentoRepository lancamentos;

    public UsuarioController(CadastroDeUsuarios cadastro, ConsultaDeSaldo saldos, UsuarioRepository usuarios,
                             LancamentoRepository lancamentos) {
        this.cadastro = cadastro;
        this.saldos = saldos;
        this.usuarios = usuarios;
        this.lancamentos = lancamentos;
    }

    public record Cadastro(@NotBlank @Size(max = 120) String nome,
                           @NotBlank @Email @Size(max = 200) String email,
                           @NotBlank @Size(max = 140) String chavePix,
                           @Size(max = 20) String codigoIndicacao) {
    }

    /** Never returns e-mail or PIX key: they were given by the user and stay encrypted here. */
    public record UsuarioCadastrado(UUID id, String nome, String codigoIndicacao, UUID indicadoPor, Instant cadastradoEm) {

        static UsuarioCadastrado de(Usuario usuario) {
            return new UsuarioCadastrado(usuario.id(), usuario.nome(), usuario.codigoIndicacao(), usuario.indicadoPor(),
                    usuario.criadoEm());
        }
    }

    public record ItemDoExtrato(UUID id, TipoLancamento tipo, BigDecimal valor, String origem, UUID referenciaId,
                                Instant criadoEm) {

        static ItemDoExtrato de(Lancamento lancamento) {
            return new ItemDoExtrato(lancamento.id(), lancamento.tipo(), lancamento.valor(), lancamento.origem(),
                    lancamento.referenciaId(), lancamento.criadoEm());
        }
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public UsuarioCadastrado cadastrar(@Valid @RequestBody Cadastro dados) {
        return UsuarioCadastrado.de(cadastro.cadastrar(new CadastroDeUsuarios.NovoUsuario(dados.nome(), dados.email(),
                dados.chavePix(), dados.codigoIndicacao())));
    }

    @GetMapping("/{usuarioId}")
    @Transactional(readOnly = true)
    public UsuarioCadastrado buscar(@PathVariable UUID usuarioId) {
        return usuarios.findById(usuarioId).map(UsuarioCadastrado::de)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Usuário " + usuarioId + " não encontrado."));
    }

    @GetMapping("/{usuarioId}/saldo")
    public ConsultaDeSaldo.SaldoConsultado saldo(@PathVariable UUID usuarioId) {
        return saldos.consultar(usuarioId);
    }

    @GetMapping("/{usuarioId}/extrato")
    @Transactional(readOnly = true)
    public List<ItemDoExtrato> extrato(@PathVariable UUID usuarioId) {
        buscar(usuarioId);
        return lancamentos.findByUsuarioIdOrderByCriadoEmAsc(usuarioId).stream().map(ItemDoExtrato::de).toList();
    }
}
