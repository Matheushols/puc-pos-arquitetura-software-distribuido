package br.pucminas.garagem.anuncios.graphql;

import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.function.Function;

import org.springframework.graphql.data.method.annotation.Argument;
import org.springframework.graphql.data.method.annotation.ContextValue;
import org.springframework.graphql.data.method.annotation.MutationMapping;
import org.springframework.stereotype.Controller;

import br.pucminas.garagem.anuncios.dominio.Anunciante;
import br.pucminas.garagem.anuncios.dominio.Anuncio;
import br.pucminas.garagem.anuncios.dominio.Cambio;
import br.pucminas.garagem.anuncios.dominio.CodigoErro;
import br.pucminas.garagem.anuncios.dominio.GestaoDeAnuncios;
import br.pucminas.garagem.anuncios.dominio.NovoAnuncio;
import br.pucminas.garagem.anuncios.dominio.Resultado;
import br.pucminas.garagem.anuncios.dominio.StatusAnuncio;
import br.pucminas.garagem.anuncios.dominio.Violacao;
import br.pucminas.garagem.plataforma.identidade.Identidade;
import br.pucminas.garagem.plataforma.paginacao.Id;

/** Mutations: business errors come back as data in the payload, never in {@code errors} (section 19.1). */
@Controller
class GestaoController {

    private final GestaoDeAnuncios gestao;

    GestaoController(GestaoDeAnuncios gestao) {
        this.gestao = gestao;
    }

    record PublicarAnuncioInput(String titulo, String marca, String modelo, String codigoFipe, BigDecimal preco,
            int ano, int quilometragem, Cambio cambio, String cidade, String placa, List<String> opcionais,
            List<String> fotos) {

        NovoAnuncio novoAnuncio() {
            return new NovoAnuncio(titulo.strip(), marca.strip(), modelo.strip(), codigoFipe, preco, ano,
                    quilometragem, cambio, cidade.strip(), placa.replace("-", "").toUpperCase(Locale.ROOT),
                    opcionais == null ? List.of() : opcionais, fotos);
        }
    }

    record AdicionarFotosInput(String anuncioId, List<String> fotos) {
    }

    record AlterarPrecoInput(String anuncioId, BigDecimal novoPreco) {
    }

    record MudarStatusInput(String anuncioId) {
    }

    record Payload(Anuncio anuncio, List<Violacao> erros) {
    }

    @MutationMapping
    Payload publicarAnuncio(@Argument PublicarAnuncioInput input, @ContextValue Identidade identidade) {
        return payload(gestao.publicar(vendedor(identidade), input.novoAnuncio()));
    }

    @MutationMapping
    Payload adicionarFotos(@Argument AdicionarFotosInput input, @ContextValue Identidade identidade) {
        Anunciante vendedor = vendedor(identidade);
        return sobre(input.anuncioId(), id -> gestao.adicionarFotos(vendedor, id, input.fotos()));
    }

    @MutationMapping
    Payload alterarPreco(@Argument AlterarPrecoInput input, @ContextValue Identidade identidade) {
        Anunciante vendedor = vendedor(identidade);
        return sobre(input.anuncioId(), id -> gestao.alterarPreco(vendedor, id, input.novoPreco()));
    }

    @MutationMapping
    Payload pausarAnuncio(@Argument MudarStatusInput input, @ContextValue Identidade identidade) {
        return mudarStatus(input, identidade, StatusAnuncio.PAUSADO);
    }

    @MutationMapping
    Payload reativarAnuncio(@Argument MudarStatusInput input, @ContextValue Identidade identidade) {
        return mudarStatus(input, identidade, StatusAnuncio.ATIVO);
    }

    @MutationMapping
    Payload marcarVendido(@Argument MudarStatusInput input, @ContextValue Identidade identidade) {
        return mudarStatus(input, identidade, StatusAnuncio.VENDIDO);
    }

    @MutationMapping
    Payload suspenderAnuncio(@Argument MudarStatusInput input, @ContextValue Identidade identidade) {
        return moderar(input, identidade, StatusAnuncio.SUSPENSO);
    }

    @MutationMapping
    Payload liberarAnuncio(@Argument MudarStatusInput input, @ContextValue Identidade identidade) {
        return moderar(input, identidade, StatusAnuncio.ATIVO);
    }

    private Payload mudarStatus(MudarStatusInput input, Identidade identidade, StatusAnuncio destino) {
        Anunciante vendedor = vendedor(identidade);
        return sobre(input.anuncioId(), id -> gestao.mudarStatus(vendedor, id, destino));
    }

    /** The gateway already checks the scope of the schema. It is checked again here (section 20, API5). */
    private Payload moderar(MudarStatusInput input, Identidade identidade, StatusAnuncio destino) {
        identidade.exigirPapel(Identidade.MODERADOR);
        return sobre(input.anuncioId(), id -> gestao.moderar(id, destino));
    }

    private static Anunciante vendedor(Identidade identidade) {
        return new Anunciante(identidade.exigirVendedor(), identidade.temPapel(Identidade.LOJISTA));
    }

    private static Payload sobre(String anuncioId, Function<UUID, Resultado> comando) {
        return payload(Id.ANUNCIO.ler(anuncioId).map(comando).orElseGet(() -> Resultado.recusado(
                Violacao.em("anuncioId", CodigoErro.ANUNCIO_INDISPONIVEL, "Anúncio não encontrado"))));
    }

    private static Payload payload(Resultado resultado) {
        return new Payload(resultado.anuncio(), resultado.violacoes());
    }
}
