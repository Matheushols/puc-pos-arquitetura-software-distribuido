package br.pucminas.garagem.interacoes.dominio;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** RN09 and the life cycle of section 17.2. */
@Service
public class GestaoDePropostas {

    private final AnunciosRef anuncios;
    private final Propostas propostas;
    private final ApplicationEventPublisher publicador;
    private final Clock relogio;

    public GestaoDePropostas(AnunciosRef anuncios, Propostas propostas, ApplicationEventPublisher publicador,
            Clock relogio) {
        this.anuncios = anuncios;
        this.propostas = propostas;
        this.publicador = publicador;
        this.relogio = relogio;
    }

    /** Who answers: a buyer, who may also be a seller. */
    public record Autor(UUID usuarioId, UUID vendedorId) {
    }

    @Transactional
    public Resultado<Proposta> enviar(Autor comprador, UUID anuncioId, BigDecimal valor) {
        Optional<AnuncioRef> encontrado = anuncios.travar(anuncioId).filter(AnuncioRef::ativo);
        if (encontrado.isEmpty() || encontrado.get().vendedorId().equals(comprador.vendedorId())) {
            return recusada("anuncioId", CodigoErro.ANUNCIO_INDISPONIVEL, "Este anúncio não aceita a sua proposta");
        }
        AnuncioRef anuncio = encontrado.get();
        BigDecimal minimo = Proposta.minimo(anuncio.precoAtual());
        if (valor.compareTo(minimo) < 0) {
            return recusada("valor", CodigoErro.PROPOSTA_ABAIXO_DO_MINIMO,
                    "A proposta mínima é de 70% do preço: R$ " + minimo);
        }
        Instant agora = relogio.instant();
        propostas.expirar(agora);
        Proposta proposta = Proposta.abrir(anuncioId, comprador.usuarioId(), valor, agora);
        if (!propostas.incluir(proposta)) {
            return recusada("anuncioId", CodigoErro.PROPOSTA_JA_ABERTA,
                    "Você já tem uma proposta em andamento neste anúncio");
        }
        publicador.publishEvent(new PropostaRecebida(anuncio.vendedorId(), proposta));
        return Resultado.ok(proposta);
    }

    /** The turn belongs to the seller while ABERTA, and to the buyer while CONTRAPROPOSTA. */
    @Transactional
    public Resultado<Proposta> responder(Autor autor, UUID propostaId, AcaoProposta acao, BigDecimal valor) {
        Optional<Proposta> encontrada = propostas.travar(propostaId);
        if (encontrada.isEmpty() || !participa(autor, encontrada.get())) {
            return recusada("propostaId", CodigoErro.NAO_ENCONTRADO, "Proposta não encontrada");
        }
        Proposta proposta = encontrada.get();
        if (proposta.expirou(relogio.instant())) {
            propostas.atualizar(proposta.com(StatusProposta.EXPIRADA));
            return recusada("propostaId", CodigoErro.PROPOSTA_ENCERRADA, "A proposta expirou");
        }
        if (!proposta.status().emNegociacao()) {
            return recusada("propostaId", CodigoErro.PROPOSTA_ENCERRADA, "A proposta já foi encerrada");
        }
        boolean vezDoVendedor = proposta.status() == StatusProposta.ABERTA;
        if (vezDoVendedor != eOVendedor(autor, proposta)) {
            return recusada("propostaId", CodigoErro.NAO_E_DONO, "É a outra parte que precisa responder agora");
        }
        return switch (acao) {
            case ACEITAR -> gravar(proposta.com(StatusProposta.ACEITA));
            case RECUSAR -> gravar(proposta.com(StatusProposta.RECUSADA));
            case CONTRAPROPOR -> contrapropor(proposta, vezDoVendedor, valor);
        };
    }

    private Resultado<Proposta> contrapropor(Proposta proposta, boolean vezDoVendedor, BigDecimal valor) {
        if (!vezDoVendedor) {
            return recusada("acao", CodigoErro.VALOR_INVALIDO, "O comprador aceita ou recusa a contraproposta");
        }
        if (valor == null || valor.compareTo(proposta.valor()) <= 0) {
            return recusada("valor", CodigoErro.VALOR_INVALIDO, "A contraproposta precisa ser maior que a proposta");
        }
        return gravar(proposta.contrapropor(valor, relogio.instant()));
    }

    private Resultado<Proposta> gravar(Proposta proposta) {
        propostas.atualizar(proposta);
        return Resultado.ok(proposta);
    }

    /** To anyone else the proposal does not exist: it is visible only to the two parties (section 20). */
    private boolean participa(Autor autor, Proposta proposta) {
        return proposta.compradorId().equals(autor.usuarioId()) || eOVendedor(autor, proposta);
    }

    private boolean eOVendedor(Autor autor, Proposta proposta) {
        return autor.vendedorId() != null && anuncios.porId(proposta.anuncioId())
                .filter(anuncio -> anuncio.vendedorId().equals(autor.vendedorId())).isPresent();
    }

    private static Resultado<Proposta> recusada(String campo, CodigoErro codigo, String mensagem) {
        return Resultado.recusado(Violacao.em(campo, codigo, mensagem));
    }
}
