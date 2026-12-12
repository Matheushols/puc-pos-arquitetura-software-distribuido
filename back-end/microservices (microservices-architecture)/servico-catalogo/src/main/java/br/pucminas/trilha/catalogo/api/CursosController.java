package br.pucminas.trilha.catalogo.api;

import br.pucminas.trilha.catalogo.aplicacao.Cursos;
import br.pucminas.trilha.plataforma.seguranca.Usuario;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/api/v1/cursos")
@Tag(name = "Cursos")
public class CursosController {

    private final Cursos cursos;

    public CursosController(Cursos cursos) {
        this.cursos = cursos;
    }

    @PostMapping
    @Operation(summary = "Cria um curso em rascunho (instrutor)")
    public ResponseEntity<CursoResposta> criar(@AuthenticationPrincipal Jwt token, @Valid @RequestBody NovoCurso pedido) {
        CursoResposta criado = CursoResposta.de(cursos.criar(Usuario.de(token), pedido.paraConteudo()));
        return ResponseEntity.created(URI.create("/api/v1/cursos/" + criado.id())).body(criado);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Edita o curso. Num curso publicado, gera uma nova versão (RN02)")
    public CursoResposta atualizar(@AuthenticationPrincipal Jwt token, @PathVariable String id,
                                   @Valid @RequestBody NovoCurso pedido) {
        return CursoResposta.de(cursos.atualizar(id, Usuario.de(token), pedido.paraConteudo()));
    }

    @PostMapping("/{id}/publicacao")
    @Operation(summary = "Envia o rascunho para aprovação do administrador")
    public CursoResposta pedirPublicacao(@AuthenticationPrincipal Jwt token, @PathVariable String id) {
        return CursoResposta.de(cursos.pedirPublicacao(id, Usuario.de(token)));
    }

    @PostMapping("/{id}/aprovacao")
    @Operation(summary = "Aprova e publica o curso (administrador)")
    public CursoResposta aprovar(@PathVariable String id) {
        return CursoResposta.de(cursos.aprovar(id));
    }

    @PostMapping("/{id}/despublicacao")
    @Operation(summary = "Retira o curso do catálogo (administrador)")
    public CursoResposta despublicar(@PathVariable String id) {
        return CursoResposta.de(cursos.despublicar(id));
    }

    @GetMapping("/destaques")
    @Operation(summary = "Cursos em destaque: o plano B da busca (seção 9.5)")
    public List<CursoResumo> destaques() {
        return cursos.destaques().stream().map(CursoResumo::de).toList();
    }

    @GetMapping("/{id}")
    @Operation(summary = "Curso com módulos e aulas")
    public CursoResposta consultar(@AuthenticationPrincipal Jwt token, @PathVariable String id) {
        return CursoResposta.de(cursos.consultar(id, token == null ? null : Usuario.de(token)));
    }
}
