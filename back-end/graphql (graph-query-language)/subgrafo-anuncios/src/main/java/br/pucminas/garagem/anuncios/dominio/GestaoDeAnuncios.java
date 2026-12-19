package br.pucminas.garagem.anuncios.dominio;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Commands over ads: each one changes the ad and records the event in a single transaction. */
@Service
public class GestaoDeAnuncios {

    private final Anuncios anuncios;
    private final Fotos fotos;
    private final Eventos eventos;
    private final Clock relogio;

    public GestaoDeAnuncios(Anuncios anuncios, Fotos fotos, Eventos eventos, Clock relogio) {
        this.anuncios = anuncios;
        this.fotos = fotos;
        this.eventos = eventos;
        this.relogio = relogio;
    }

    @Transactional
    public Resultado publicar(Anunciante vendedor, NovoAnuncio novo) {
        List<Violacao> violacoes = RegrasPublicacao.dados(novo);
        if (!violacoes.isEmpty()) {
            return Resultado.recusado(violacoes);
        }
        boolean rascunho = novo.fotos().size() < RegrasPublicacao.MINIMO_DE_FOTOS;
        if (!rascunho) {
            Optional<Violacao> limite = limite(vendedor);
            if (limite.isPresent()) {
                return Resultado.recusado(limite.get());
            }
        }
        Anuncio anuncio = criar(vendedor, novo, rascunho ? StatusAnuncio.RASCUNHO : StatusAnuncio.ATIVO);
        anuncios.inserir(anuncio, novo.placa());
        fotos.acrescentar(anuncio.id(), Foto.ORDEM_DA_CAPA, novo.fotos());
        if (rascunho) {
            return new Resultado(anuncio, List.of(RegrasPublicacao.fotosInsuficientes()));
        }
        eventos.publicado(anuncio, anuncio.publicadoEm());
        return Resultado.ok(anuncio);
    }

    @Transactional
    public Resultado adicionarFotos(Anunciante vendedor, UUID anuncioId, List<String> novas) {
        return comoDono(vendedor, anuncioId, anuncio -> {
            int guardadas = fotos.contar(anuncioId);
            Optional<Violacao> violacao = RegrasPublicacao.fotos(guardadas, novas);
            if (violacao.isPresent()) {
                return Resultado.recusado(violacao.get());
            }
            boolean completa = guardadas + novas.size() >= RegrasPublicacao.MINIMO_DE_FOTOS;
            if (anuncio.status() == StatusAnuncio.RASCUNHO && completa) {
                return publicarRascunho(vendedor, anuncio, guardadas, novas);
            }
            fotos.acrescentar(anuncioId, guardadas + 1, novas);
            return completa ? Resultado.ok(anuncio)
                    : new Resultado(anuncio, List.of(RegrasPublicacao.fotosInsuficientes()));
        });
    }

    @Transactional
    public Resultado alterarPreco(Anunciante vendedor, UUID anuncioId, BigDecimal novoPreco) {
        Optional<Violacao> foraDaFaixa = RegrasPublicacao.preco("novoPreco", novoPreco);
        if (foraDaFaixa.isPresent()) {
            return Resultado.recusado(foraDaFaixa.get());
        }
        return comoDono(vendedor, anuncioId, anuncio -> {
            if (anuncio.status() == StatusAnuncio.VENDIDO) {
                return indisponivel();
            }
            if (anuncio.preco().compareTo(novoPreco) == 0) {
                return Resultado.ok(anuncio);
            }
            Instant agora = relogio.instant();
            Anuncio alterado = anuncio.comPreco(novoPreco);
            anuncios.mudarPreco(anuncioId, anuncio.preco(), novoPreco, agora);
            eventos.precoAlterado(alterado, anuncio.preco(), agora);
            return Resultado.ok(alterado);
        });
    }

    @Transactional
    public Resultado mudarStatus(Anunciante vendedor, UUID anuncioId, StatusAnuncio destino) {
        return comoDono(vendedor, anuncioId, anuncio -> {
            // a suspended ad comes back only through a moderator, and a draft only with its photos
            boolean reativacao = destino == StatusAnuncio.ATIVO;
            if (reativacao && anuncio.status() != StatusAnuncio.PAUSADO) {
                return transicaoInvalida(anuncio, destino);
            }
            Optional<Violacao> limite = reativacao ? limite(vendedor) : Optional.empty();
            return limite.map(Resultado::recusado).orElseGet(() -> transitar(anuncio, destino));
        });
    }

    /** Moderation: any ad, but only between ATIVO and SUSPENSO. */
    @Transactional
    public Resultado moderar(UUID anuncioId, StatusAnuncio destino) {
        return anuncios.travar(anuncioId)
                .map(anuncio -> destino == StatusAnuncio.ATIVO && anuncio.status() != StatusAnuncio.SUSPENSO
                        ? transicaoInvalida(anuncio, destino)
                        : transitar(anuncio, destino))
                .orElseGet(GestaoDeAnuncios::indisponivel);
    }

    private Resultado publicarRascunho(Anunciante vendedor, Anuncio rascunho, int guardadas, List<String> novas) {
        Optional<Violacao> limite = limite(vendedor);
        if (limite.isPresent()) {
            return Resultado.recusado(limite.get());
        }
        Instant agora = relogio.instant();
        fotos.acrescentar(rascunho.id(), guardadas + 1, novas);
        anuncios.publicarRascunho(rascunho.id(), agora);
        Anuncio publicado = anuncios.porId(rascunho.id()).orElseThrow();
        eventos.publicado(publicado, agora);
        return Resultado.ok(publicado);
    }

    private Resultado transitar(Anuncio anuncio, StatusAnuncio destino) {
        if (!anuncio.status().podeIrPara(destino)) {
            return transicaoInvalida(anuncio, destino);
        }
        Anuncio alterado = anuncio.comStatus(destino);
        anuncios.mudarStatus(anuncio.id(), destino);
        eventos.statusAlterado(alterado, relogio.instant());
        return Resultado.ok(alterado);
    }

    private Resultado comoDono(Anunciante vendedor, UUID anuncioId, Function<Anuncio, Resultado> comando) {
        Optional<Anuncio> encontrado = anuncios.travar(anuncioId);
        if (encontrado.isEmpty()) {
            return indisponivel();
        }
        if (!encontrado.get().vendedorId().equals(vendedor.id())) {
            return Resultado.recusado(Violacao.em("anuncioId", CodigoErro.NAO_E_DONO,
                    "Só o dono do anúncio pode fazer isto"));
        }
        return comando.apply(encontrado.get());
    }

    private Optional<Violacao> limite(Anunciante vendedor) {
        if (vendedor.lojista()) {
            return Optional.empty();
        }
        anuncios.travarVendedor(vendedor.id());
        int ativos = anuncios.contarAtivos(List.of(vendedor.id())).getOrDefault(vendedor.id(), 0);
        return RegrasPublicacao.limite(false, ativos);
    }

    private Anuncio criar(Anunciante vendedor, NovoAnuncio novo, StatusAnuncio status) {
        return new Anuncio(UUID.randomUUID(), vendedor.id(), novo.codigoFipe(), novo.titulo(), novo.marca(),
                novo.modelo(), novo.preco(), novo.ano(), novo.quilometragem(), novo.cambio(), novo.cidade(),
                novo.opcionais(), RegrasPublicacao.finalDaPlaca(novo.placa()), status, 0, relogio.instant());
    }

    private static Resultado indisponivel() {
        return Resultado.recusado(Violacao.em("anuncioId", CodigoErro.ANUNCIO_INDISPONIVEL,
                "Anúncio não encontrado ou encerrado"));
    }

    private static Resultado transicaoInvalida(Anuncio anuncio, StatusAnuncio destino) {
        return Resultado.recusado(Violacao.em("anuncioId", CodigoErro.TRANSICAO_INVALIDA,
                "Um anúncio " + anuncio.status() + " não pode passar a " + destino));
    }
}
