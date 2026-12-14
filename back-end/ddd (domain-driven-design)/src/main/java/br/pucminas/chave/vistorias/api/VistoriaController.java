package br.pucminas.chave.vistorias.api;

import br.pucminas.chave.comum.ContratoId;
import br.pucminas.chave.comum.Dinheiro;
import br.pucminas.chave.plataforma.seguranca.UsuarioAtual;
import br.pucminas.chave.vistorias.aplicacao.RegistroDeVistorias;
import br.pucminas.chave.vistorias.dominio.Ambiente;
import br.pucminas.chave.vistorias.dominio.EstadoItem;
import br.pucminas.chave.vistorias.dominio.ItemVistoriado;
import br.pucminas.chave.vistorias.dominio.Reparo;
import br.pucminas.chave.vistorias.dominio.ReparoId;
import br.pucminas.chave.vistorias.dominio.Vistoria;
import br.pucminas.chave.vistorias.dominio.VistoriaId;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Section 17, context Vistorias. */
@RestController
class VistoriaController {

    private final RegistroDeVistorias registro;
    private final UsuarioAtual usuario;

    VistoriaController(RegistroDeVistorias registro, UsuarioAtual usuario) {
        this.registro = registro;
        this.usuario = usuario;
    }

    record AmbienteInformado(@NotBlank String nome, @NotEmpty List<@Valid ItemInformado> itens) {

        Ambiente paraDominio() {
            return new Ambiente(nome, itens.stream().map(ItemInformado::paraDominio).toList());
        }
    }

    record ItemInformado(@NotBlank String nome, @NotNull EstadoItem estado, String observacao) {

        ItemVistoriado paraDominio() {
            return new ItemVistoriado(nome, estado, observacao);
        }
    }

    record Conclusao(@NotEmpty List<@Valid AmbienteInformado> ambientes) {
    }

    record ReparoInformado(@NotBlank String ambiente, @NotBlank String item, @NotNull EstadoItem estado,
                           @NotBlank String descricao, @NotNull Dinheiro orcamento) {
    }

    record Resolucao(boolean mantido) {
    }

    record ReparoResposta(ReparoId id, String ambiente, String item, String descricao, Dinheiro orcamento,
                          Instant apontadoEm, String status) {

        static ReparoResposta de(Reparo r) {
            return new ReparoResposta(r.id(), r.ambiente(), r.item(), r.descricao(), r.orcamento(), r.apontadoEm(),
                    r.status().name());
        }
    }

    record VistoriaResposta(VistoriaId id, ContratoId contratoId, String tipo, LocalDate agendadaPara, String status,
                            String vistoriador, Instant concluidaEm, List<Ambiente> ambientes,
                            List<ReparoResposta> reparos) {

        static VistoriaResposta de(Vistoria v) {
            return new VistoriaResposta(v.id(), v.contratoId(), v.tipo().name(), v.agendadaPara(), v.status().name(),
                    v.vistoriador(), v.concluidaEm(), v.ambientes(),
                    v.reparos().stream().map(ReparoResposta::de).toList());
        }
    }

    @GetMapping("/api/v1/contratos/{id}/vistorias")
    List<VistoriaResposta> doContrato(@PathVariable UUID id) {
        return registro.doContrato(new ContratoId(id), usuario.pessoaId(), equipe()).stream()
                .map(VistoriaResposta::de).toList();
    }

    @GetMapping("/api/v1/vistorias/{id}")
    VistoriaResposta consultar(@PathVariable UUID id) {
        return VistoriaResposta.de(registro.consultar(new VistoriaId(id), usuario.pessoaId(), equipe()));
    }

    @PostMapping("/api/v1/vistorias/{id}/reparos")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('VISTORIADOR')")
    ReparoResposta apontarReparo(@PathVariable UUID id, @Valid @RequestBody ReparoInformado reparo) {
        return ReparoResposta.de(registro.apontarReparo(new VistoriaId(id), reparo.ambiente(), reparo.item(),
                reparo.estado(), reparo.descricao(), reparo.orcamento()));
    }

    @PostMapping("/api/v1/vistorias/{id}/conclusao")
    @PreAuthorize("hasRole('VISTORIADOR')")
    VistoriaResposta concluir(@PathVariable UUID id, @Valid @RequestBody Conclusao conclusao) {
        List<Ambiente> ambientes = conclusao.ambientes().stream().map(AmbienteInformado::paraDominio).toList();
        return VistoriaResposta.de(registro.concluir(new VistoriaId(id), ambientes, usuario.login()));
    }

    @PostMapping("/api/v1/vistorias/{id}/reparos/{reparoId}/contestacao")
    VistoriaResposta contestar(@PathVariable UUID id, @PathVariable UUID reparoId) {
        return VistoriaResposta.de(registro.contestar(new VistoriaId(id), new ReparoId(reparoId),
                usuario.pessoaId()));
    }

    @PostMapping("/api/v1/vistorias/{id}/reparos/{reparoId}/resolucao")
    @PreAuthorize("hasAnyRole('ANALISTA', 'OPERACAO')")
    VistoriaResposta resolver(@PathVariable UUID id, @PathVariable UUID reparoId,
                              @RequestBody Resolucao resolucao) {
        return VistoriaResposta.de(registro.resolverContestacao(new VistoriaId(id), new ReparoId(reparoId),
                resolucao.mantido()));
    }

    private boolean equipe() {
        return usuario.temPapel("VISTORIADOR") || usuario.temPapel("ANALISTA") || usuario.temPapel("OPERACAO");
    }
}
