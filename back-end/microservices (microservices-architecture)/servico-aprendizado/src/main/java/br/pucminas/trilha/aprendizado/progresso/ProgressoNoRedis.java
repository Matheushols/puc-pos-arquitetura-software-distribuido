package br.pucminas.trilha.aprendizado.progresso;

import br.pucminas.trilha.aprendizado.dominio.ProgressoDaAula;
import org.springframework.data.redis.core.Cursor;
import org.springframework.data.redis.core.ScanOptions;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.IntSupplier;
import java.util.function.Supplier;

/**
 * Section 10.2: Redis takes the writes of the player (one every 15 s per student). It is never the source of truth:
 * every key can be rebuilt from PostgreSQL, so wiping it loses at most the last flush interval (T19).
 */
@Component
public class ProgressoNoRedis {

    static final String SUJOS = "progresso:sujos";
    static final String PENDENTES = "minutos:pendentes";
    static final String ENVIANDO = "minutos:enviando:";
    private static final Duration VALIDADE_DO_PROGRESSO = Duration.ofDays(30);
    private static final Duration VALIDADE_DO_MES = Duration.ofDays(40);

    private final StringRedisTemplate redis;

    public ProgressoNoRedis(StringRedisTemplate redis) {
        this.redis = redis;
    }

    /** The progress of an enrollment; on a miss it is loaded back from PostgreSQL. */
    public Map<String, ProgressoDaAula> carregar(UUID matriculaId, Supplier<Map<String, ProgressoDaAula>> doBanco) {
        String chave = chaveDoProgresso(matriculaId);
        Map<Object, Object> campos = redis.opsForHash().entries(chave);
        if (!campos.isEmpty()) {
            Map<String, ProgressoDaAula> progresso = new LinkedHashMap<>();
            campos.forEach((aula, valor) -> progresso.put((String) aula, ler((String) aula, (String) valor)));
            return progresso;
        }
        Map<String, ProgressoDaAula> progresso = new LinkedHashMap<>(doBanco.get());
        if (!progresso.isEmpty()) {
            Map<String, String> valores = new HashMap<>();
            progresso.values().forEach(p -> valores.put(p.aulaId(), escrever(p)));
            redis.opsForHash().putAll(chave, valores);
            redis.expire(chave, VALIDADE_DO_PROGRESSO);
        }
        return progresso;
    }

    public void gravar(UUID matriculaId, ProgressoDaAula aula) {
        String chave = chaveDoProgresso(matriculaId);
        redis.opsForHash().put(chave, aula.aulaId(), escrever(aula));
        redis.expire(chave, VALIDADE_DO_PROGRESSO);
        redis.opsForSet().add(SUJOS, matriculaId.toString());
    }

    /** RN09: seconds of this student in this lesson already counted this month; seeded from PostgreSQL on a miss. */
    public int contadosNoMes(String alunoId, String aulaId, LocalDate dia, IntSupplier doBanco) {
        String chave = chaveDoMes(alunoId, aulaId, dia);
        String valor = redis.opsForValue().get(chave);
        if (valor == null) {
            redis.opsForValue().setIfAbsent(chave, String.valueOf(doBanco.getAsInt()), VALIDADE_DO_MES);
            valor = redis.opsForValue().get(chave);
        }
        return valor == null ? 0 : Integer.parseInt(valor);
    }

    public void contar(String alunoId, String cursoId, String aulaId, LocalDate dia, int segundos) {
        if (segundos <= 0) {
            return;
        }
        redis.opsForValue().increment(chaveDoMes(alunoId, aulaId, dia), segundos);
        redis.opsForHash().increment(PENDENTES, String.join("|", alunoId, cursoId, aulaId, dia.toString()), segundos);
    }

    public List<UUID> retirarSujos(int quantidade) {
        List<String> ids = redis.opsForSet().pop(SUJOS, quantidade);
        return ids == null ? List.of() : ids.stream().map(UUID::fromString).toList();
    }

    /**
     * Moves the pending minutes to a key of their own (RENAME is atomic: no increment is lost), and returns every
     * such key, including the ones a crashed flush left behind.
     */
    public List<String> separarPendentes() {
        if (Boolean.TRUE.equals(redis.hasKey(PENDENTES))) {
            redis.rename(PENDENTES, ENVIANDO + UUID.randomUUID());
        }
        List<String> chaves = new ArrayList<>();
        try (Cursor<String> cursor = redis.scan(ScanOptions.scanOptions().match(ENVIANDO + "*").count(100).build())) {
            cursor.forEachRemaining(chaves::add);
        }
        return chaves;
    }

    public Map<String, Integer> lerPendentes(String chave) {
        Map<String, Integer> pendentes = new HashMap<>();
        redis.opsForHash().entries(chave)
                .forEach((campo, valor) -> pendentes.put((String) campo, Integer.parseInt((String) valor)));
        return pendentes;
    }

    public void apagar(String chave) {
        redis.delete(chave);
    }

    private static String chaveDoProgresso(UUID matriculaId) {
        return "progresso:" + matriculaId;
    }

    private static String chaveDoMes(String alunoId, String aulaId, LocalDate dia) {
        return "rn09:" + alunoId + ":" + aulaId + ":" + dia.getYear() + "-" + dia.getMonthValue();
    }

    private static String escrever(ProgressoDaAula p) {
        return p.ultimaPosicao() + "," + p.segundosAssistidos() + "," + (p.concluida() ? 1 : 0);
    }

    private static ProgressoDaAula ler(String aulaId, String valor) {
        String[] partes = Objects.requireNonNull(valor).split(",");
        return new ProgressoDaAula(aulaId, Integer.parseInt(partes[0]), Integer.parseInt(partes[1]),
                partes[2].equals("1"));
    }
}
