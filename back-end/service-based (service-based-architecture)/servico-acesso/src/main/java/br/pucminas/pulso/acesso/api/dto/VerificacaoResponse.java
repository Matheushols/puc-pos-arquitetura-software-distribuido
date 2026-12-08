package br.pucminas.pulso.acesso.api.dto;

import br.pucminas.pulso.acesso.dominio.Aviso;
import br.pucminas.pulso.acesso.dominio.Decisao;
import br.pucminas.pulso.acesso.dominio.ModoDecisao;
import br.pucminas.pulso.acesso.dominio.Motivo;
import br.pucminas.pulso.acesso.negocio.ResultadoVerificacao;
import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * Section 15.3. Only the id and the first name of the student reach the turnstile (LGPD).
 * The warning only appears when there is one.
 */
public record VerificacaoResponse(boolean liberar, Motivo motivo, String mensagemVisor, AlunoNaCatraca aluno,
                                  ModoDecisao modo, @JsonInclude(JsonInclude.Include.NON_NULL) Aviso aviso) {

    public static VerificacaoResponse de(ResultadoVerificacao resultado) {
        Decisao decisao = resultado.decisao();
        AlunoNaCatraca aluno = resultado.aluno()
                .map(situacao -> new AlunoNaCatraca(situacao.alunoId(), situacao.primeiroNome()))
                .orElse(null);
        String mensagem = decisao.liberar() ? boasVindas(aluno) : decisao.motivo().mensagemVisor();
        return new VerificacaoResponse(decisao.liberar(), decisao.motivo(), mensagem, aluno, ModoDecisao.ONLINE,
                decisao.aviso());
    }

    private static String boasVindas(AlunoNaCatraca aluno) {
        return "Bom treino, " + aluno.primeiroNome() + "!";
    }

    public record AlunoNaCatraca(Long id, String primeiroNome) {
    }
}
