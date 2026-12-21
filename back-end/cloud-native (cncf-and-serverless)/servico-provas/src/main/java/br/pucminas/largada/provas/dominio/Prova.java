package br.pucminas.largada.provas.dominio;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;

/** RF01: a race as the organizer publishes it. Once published, Inscrições and Cronometragem keep their copies. */
public record Prova(UUID id, String nome, Instant largada, String cidade, int vagas, Instant aberturaInscricoes,
                    Instant cancelamentoAte, List<Lote> lotes, List<PontoControle> pontos, List<Categoria> categorias,
                    StatusProva status) {

    public static final ZoneId FUSO = ZoneId.of("America/Sao_Paulo");
    private static final Duration ANTECEDENCIA_DA_PRE_ESCALA = Duration.ofMinutes(10);
    private static final Duration DURACAO_DA_PRE_ESCALA = Duration.ofMinutes(70);

    public Prova {
        lotes = List.copyOf(lotes);
        pontos = pontos.stream().sorted(Comparator.comparingInt(PontoControle::ordem)).toList();
        categorias = List.copyOf(categorias);
    }

    /** Without a cancellation date, the rules allow it until a week before the race. */
    public static Prova rascunho(String nome, Instant largada, String cidade, int vagas, Instant abertura,
                                 Instant cancelamentoAte, List<Lote> lotes, List<PontoControle> pontos,
                                 List<Categoria> categorias) {
        Instant limite = cancelamentoAte != null ? cancelamentoAte : largada.minus(Duration.ofDays(7));
        Prova prova = new Prova(UUID.randomUUID(), nome, largada, cidade, vagas, abertura, limite, lotes, pontos,
                categorias, StatusProva.RASCUNHO);
        prova.validar();
        return prova;
    }

    public Prova publicada() {
        return new Prova(id, nome, largada, cidade, vagas, aberturaInscricoes, cancelamentoAte, lotes, pontos,
                categorias, StatusProva.PUBLICADA);
    }

    private void validar() {
        exigir(!aberturaInscricoes.isAfter(largada), "As inscrições abrem antes da largada.");
        exigir(!cancelamentoAte.isAfter(largada), "O prazo de cancelamento termina antes da largada.");
        validarLotes();
        validarPontos();
        validarCategorias();
    }

    private void validarLotes() {
        exigir(!lotes.isEmpty(), "A prova precisa de ao menos um lote de preço.");
        exigir(!lotes.getLast().temFim(), "O último lote não tem data nem quantidade final: é o preço depois dos outros.");
        exigir(nomesUnicos(lotes.stream().map(Lote::nome).toList()), "Dois lotes com o mesmo nome.");
    }

    private void validarPontos() {
        exigir(pontos.size() >= 2, "A prova precisa de ao menos dois pontos de controle: largada e chegada.");
        exigir(nomesUnicos(pontos.stream().map(PontoControle::codigo).toList()), "Dois pontos com o mesmo código.");
        boolean emOrdem = IntStream.range(1, pontos.size()).allMatch(i ->
                pontos.get(i).ordem() > pontos.get(i - 1).ordem() && pontos.get(i).distanciaM() > pontos.get(i - 1).distanciaM());
        exigir(emOrdem, "Os pontos de controle avançam em ordem e em distância.");
    }

    /** A category never runs out of numbers before the race runs out of places, even with cancellations. */
    private void validarCategorias() {
        exigir(!categorias.isEmpty(), "A prova precisa de ao menos uma categoria.");
        exigir(nomesUnicos(categorias.stream().map(Categoria::nome).toList()), "Duas categorias com o mesmo nome.");
        for (Categoria categoria : categorias) {
            exigir(categoria.peitoDe() > 0 && categoria.peitoAte() >= categoria.peitoDe(), "Faixa de números inválida em " + categoria.nome() + ".");
            exigir(categoria.tamanhoDaFaixa() >= vagas, "A faixa de " + categoria.nome() + " tem menos números que as vagas.");
        }
        for (int i = 0; i < categorias.size(); i++) {
            for (int j = i + 1; j < categorias.size(); j++) {
                exigir(!categorias.get(i).cruzaCom(categorias.get(j)), "As faixas de números das categorias se cruzam.");
            }
        }
    }

    /** Section 12.3: the replicas go up 10 minutes before the opening and come down an hour after it. */
    public PreEscala preEscala() {
        ZonedDateTime inicio = aberturaInscricoes.minus(ANTECEDENCIA_DA_PRE_ESCALA).atZone(FUSO);
        ZonedDateTime fim = inicio.plus(DURACAO_DA_PRE_ESCALA);
        return new PreEscala(cron(inicio), cron(fim));
    }

    public record PreEscala(String inicio, String fim) {
    }

    private static String cron(ZonedDateTime instante) {
        return "%d %d %d %d *".formatted(instante.getMinute(), instante.getHour(), instante.getDayOfMonth(), instante.getMonthValue());
    }

    private static boolean nomesUnicos(List<String> nomes) {
        return nomes.stream().allMatch(new HashSet<>()::add);
    }

    private static void exigir(boolean condicao, String mensagem) {
        if (!condicao) {
            throw new ProvaInvalidaException(mensagem);
        }
    }
}
