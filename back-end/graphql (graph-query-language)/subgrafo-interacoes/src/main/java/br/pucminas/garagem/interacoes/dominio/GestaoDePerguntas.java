package br.pucminas.garagem.interacoes.dominio;

import java.time.Clock;
import java.util.Optional;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class GestaoDePerguntas {

    private final AnunciosRef anuncios;
    private final Perguntas perguntas;
    private final ModeracaoTexto moderacao;
    private final Clock relogio;

    public GestaoDePerguntas(AnunciosRef anuncios, Perguntas perguntas, ModeracaoTexto moderacao, Clock relogio) {
        this.anuncios = anuncios;
        this.perguntas = perguntas;
        this.moderacao = moderacao;
        this.relogio = relogio;
    }

    @Transactional
    public Resultado<Pergunta> perguntar(UUID compradorId, UUID anuncioId, String texto) {
        Optional<Violacao> violacao = moderacao.avaliar("texto", texto);
        if (violacao.isPresent()) {
            return Resultado.recusado(violacao.get());
        }
        if (anuncios.porId(anuncioId).filter(AnuncioRef::ativo).isEmpty()) {
            return Resultado.recusado(Violacao.em("anuncioId", CodigoErro.ANUNCIO_INDISPONIVEL,
                    "Anúncio não encontrado ou fora do ar"));
        }
        Pergunta pergunta = new Pergunta(UUID.randomUUID(), anuncioId, compradorId, texto.strip(), null,
                relogio.instant());
        perguntas.incluir(pergunta);
        return Resultado.ok(pergunta);
    }

    /** The answer is public too, so it goes through the same moderation. */
    @Transactional
    public Resultado<Pergunta> responder(UUID vendedorId, UUID perguntaId, String resposta) {
        Optional<Violacao> violacao = moderacao.avaliar("resposta", resposta);
        if (violacao.isPresent()) {
            return Resultado.recusado(violacao.get());
        }
        Optional<Pergunta> encontrada = perguntas.travar(perguntaId);
        if (encontrada.isEmpty()) {
            return Resultado.recusado(Violacao.em("perguntaId", CodigoErro.NAO_ENCONTRADO, "Pergunta não encontrada"));
        }
        Pergunta pergunta = encontrada.get();
        if (anuncios.porId(pergunta.anuncioId()).filter(a -> a.vendedorId().equals(vendedorId)).isEmpty()) {
            return Resultado.recusado(Violacao.em("perguntaId", CodigoErro.NAO_E_DONO,
                    "Só o dono do anúncio pode responder"));
        }
        if (pergunta.resposta() != null) {
            return Resultado.recusado(Violacao.em("perguntaId", CodigoErro.PERGUNTA_JA_RESPONDIDA,
                    "Esta pergunta já foi respondida"));
        }
        perguntas.responder(perguntaId, resposta.strip());
        return Resultado.ok(pergunta.respondida(resposta.strip()));
    }
}
