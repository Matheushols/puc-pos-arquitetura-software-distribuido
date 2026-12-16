package br.pucminas.bloco.casosdeuso.cadastro;

import br.pucminas.bloco.casosdeuso.comum.SaidaComum;
import br.pucminas.bloco.entidades.CondominioId;
import br.pucminas.bloco.entidades.Razao;

public interface SaidaCadastro extends SaidaComum {

    void apresentar(RespostaUnidades resposta);

    /** RN01. */
    void fracoesInvalidas(Razao soma);

    void unidadesJaCadastradas(CondominioId condominio);

    void identificacaoRepetida(String identificacao);
}
