package br.pucminas.chave.locacao.aplicacao;

import br.pucminas.chave.comum.ContratoId;
import br.pucminas.chave.comum.NaoEncontrado;
import br.pucminas.chave.comum.PessoaId;
import br.pucminas.chave.locacao.dominio.contrato.Contrato;
import br.pucminas.chave.locacao.dominio.contrato.Contratos;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ConsultaDeContratos {

    private final Contratos contratos;

    ConsultaDeContratos(Contratos contratos) {
        this.contratos = contratos;
    }

    @Transactional(readOnly = true)
    public Contrato consultar(ContratoId id, PessoaId solicitante) {
        Contrato contrato = contratos.porId(id).orElseThrow(() -> new NaoEncontrado("Contrato", id));
        contrato.exigirParte(solicitante);
        return contrato;
    }
}
