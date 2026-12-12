package br.pucminas.trilha.catalogo.eventos;

import br.pucminas.trilha.plataforma.eventos.Evento;

/** contratos/eventos/esquemas/CursoDespublicado.json */
public record CursoDespublicado(String cursoId, int versao) implements Evento {

    @Override
    public String topico() {
        return Topicos.CATALOGO;
    }

    @Override
    public String chave() {
        return cursoId;
    }
}
