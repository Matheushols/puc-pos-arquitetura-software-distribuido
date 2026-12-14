package br.pucminas.chave.locacao.aplicacao;

import br.pucminas.chave.locacao.dominio.analise.PoliticaAnaliseInquilino;
import br.pucminas.chave.locacao.dominio.contrato.EncargosPactuados;
import br.pucminas.chave.locacao.dominio.contrato.FabricaContrato;
import br.pucminas.chave.locacao.dominio.contrato.MultaRescisoriaPactuada;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** The domain has no Spring annotation: its services and factories are created here, with the configured rules. */
@Configuration
class ConfiguracaoDoDominio {

    @Bean
    PoliticaAnaliseInquilino politicaAnaliseInquilino(RegrasDaLocacao regras) {
        return new PoliticaAnaliseInquilino(regras.analise().rendaMinimaEmAlugueis());
    }

    @Bean
    FabricaContrato fabricaContrato(RegrasDaLocacao regras) {
        return new FabricaContrato(regras.caucao().maximoEmAlugueis(),
                new MultaRescisoriaPactuada(regras.multaRescisoriaPadraoAlugueis()),
                new EncargosPactuados(regras.encargosPadrao().multaPct(), regras.encargosPadrao().jurosMesPct()));
    }
}
