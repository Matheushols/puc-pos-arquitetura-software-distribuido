package br.pucminas.bloco.adaptadores.entrada.rest;

import br.pucminas.bloco.casosdeuso.cadastro.RespostaUnidades;
import br.pucminas.bloco.casosdeuso.cadastro.SaidaCadastro;
import br.pucminas.bloco.casosdeuso.cadastro.SaidaConsultaUnidades;
import br.pucminas.bloco.entidades.CondominioId;
import br.pucminas.bloco.entidades.Razao;
import org.springframework.http.HttpStatus;

import java.util.List;

/** RF01: registering and listing units answer with the same model. */
public class ApresentadorUnidadesJson extends ApresentadorJson implements SaidaCadastro, SaidaConsultaUnidades {

    record UnidadeJson(String id, String identificacao, String fracao) {
    }

    record UnidadesJson(String condominio, String nome, int quantidade, List<UnidadeJson> unidades) {
    }

    private final HttpStatus statusDeSucesso;

    private ApresentadorUnidadesJson(HttpStatus statusDeSucesso) {
        this.statusDeSucesso = statusDeSucesso;
    }

    public static ApresentadorUnidadesJson paraCadastro() {
        return new ApresentadorUnidadesJson(HttpStatus.CREATED);
    }

    public static ApresentadorUnidadesJson paraConsulta() {
        return new ApresentadorUnidadesJson(HttpStatus.OK);
    }

    @Override
    public void apresentar(RespostaUnidades r) {
        responder(statusDeSucesso, new UnidadesJson(r.condominio().valor(), r.nome(), r.unidades().size(),
                r.unidades().stream().map(u -> new UnidadeJson(u.id().toString(), u.identificacao(),
                        u.fracao().toString())).toList()));
    }

    @Override
    public void fracoesInvalidas(Razao soma) {
        problema(HttpStatus.UNPROCESSABLE_ENTITY, "fracoes-invalidas",
                "As frações ideais somam " + soma + ", e precisam somar 1");
    }

    @Override
    public void unidadesJaCadastradas(CondominioId condominio) {
        problema(HttpStatus.CONFLICT, "unidades-ja-cadastradas",
                "O condomínio " + condominio + " já tem unidades cadastradas");
    }

    @Override
    public void identificacaoRepetida(String identificacao) {
        problema(HttpStatus.UNPROCESSABLE_ENTITY, "identificacao-repetida",
                "A unidade " + identificacao + " aparece mais de uma vez");
    }
}
