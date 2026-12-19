package br.pucminas.garagem.interacoes.dominio;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import br.pucminas.garagem.plataforma.paginacao.Pagina;

public interface Perguntas {

    void incluir(Pergunta pergunta);

    Optional<Pergunta> travar(UUID id);

    void responder(UUID id, String resposta);

    Map<UUID, List<Pergunta>> dosAnuncios(Collection<UUID> anuncios, Pagina pagina);

    Map<UUID, Integer> totais(Collection<UUID> anuncios);
}
