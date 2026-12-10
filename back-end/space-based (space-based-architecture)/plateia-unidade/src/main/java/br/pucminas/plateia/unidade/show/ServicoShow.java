package br.pucminas.plateia.unidade.show;

import br.pucminas.plateia.modelo.Bloco;
import br.pucminas.plateia.modelo.ContadorSetor;
import br.pucminas.plateia.modelo.CotaShow;
import br.pucminas.plateia.modelo.Entidade;
import br.pucminas.plateia.modelo.Lugar;
import br.pucminas.plateia.modelo.Mudanca;
import br.pucminas.plateia.modelo.Setor;
import br.pucminas.plateia.modelo.Show;
import br.pucminas.plateia.modelo.TipoSetor;
import br.pucminas.plateia.unidade.bomba.PublicadorMudancas;
import br.pucminas.plateia.unidade.erro.Erros;
import br.pucminas.plateia.unidade.grade.Grade;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * RF01. The show is sent to the pump first and synchronously, since the database is its source; only then it
 * appears in the grid. Repeating a registration that failed halfway is safe: the writer ignores repeated versions.
 */
public class ServicoShow {

    private static final BigDecimal TAXA_PADRAO = new BigDecimal("0.10");
    private static final int LOTE = 5_000;

    private final Grade grade;
    private final PublicadorMudancas bomba;
    private final Clock relogio;

    public ServicoShow(Grade grade, PublicadorMudancas bomba, Clock relogio) {
        this.grade = grade;
        this.bomba = bomba;
        this.relogio = relogio;
    }

    public Show cadastrar(PedidoShow pedido) {
        if (grade.shows().containsKey(pedido.id())) {
            throw Erros.conflito("show-existente", "Show já cadastrado", "Já existe um show com o id " + pedido.id());
        }
        List<Setor> setores = pedido.setores().stream().map(s -> paraSetor(pedido.id(), s)).toList();
        validar(pedido, setores);
        Show show = paraShow(pedido, setores);
        Map<String, Lugar> lugares = lugaresNumerados(setores);

        publicar(show, setores, lugares);
        carregarNaGrade(show, setores, lugares);
        return show;
    }

    private void validar(PedidoShow pedido, List<Setor> setores) {
        if (!pedido.inicio().isAfter(pedido.abertura())) {
            throw Erros.pedidoInvalido("O show precisa começar depois da abertura da venda.");
        }
        if (new HashSet<>(setores.stream().map(Setor::setorId).toList()).size() != setores.size()) {
            throw Erros.pedidoInvalido("Os ids dos setores se repetem.");
        }
        for (Setor setor : setores) {
            if (grade.setores().containsKey(setor.setorId())) {
                throw Erros.conflito("setor-existente", "Setor já cadastrado",
                        "O setor " + setor.setorId() + " já pertence a outro show.");
            }
            validarLugares(setor);
        }
    }

    private static void validarLugares(Setor setor) {
        int capacidadeDosBlocos = setor.blocos().stream().mapToInt(Bloco::capacidade).sum();
        if (setor.numerado() && capacidadeDosBlocos != setor.capacidade()) {
            throw Erros.pedidoInvalido("Os blocos do setor %s somam %d lugares, mas a capacidade é %d."
                    .formatted(setor.setorId(), capacidadeDosBlocos, setor.capacidade()));
        }
        if (!setor.numerado() && !setor.blocos().isEmpty()) {
            throw Erros.pedidoInvalido("O setor de pista " + setor.setorId() + " não tem lugares marcados.");
        }
        if (setor.blocos().stream().map(Bloco::nome).distinct().count() != setor.blocos().size()) {
            throw Erros.pedidoInvalido("Os blocos do setor " + setor.setorId() + " se repetem.");
        }
    }

    private static Setor paraSetor(String showId, PedidoShow.PedidoSetor pedido) {
        List<Bloco> blocos = pedido.blocos() == null ? List.of()
                : pedido.blocos().stream().map(PedidoShow.PedidoBloco::paraBloco).toList();
        return new Setor(pedido.id(), showId, pedido.nome(), pedido.tipo(),
                pedido.precoInteira().setScale(2, java.math.RoundingMode.HALF_UP), pedido.capacidade(), blocos);
    }

    private static Show paraShow(PedidoShow pedido, List<Setor> setores) {
        int lotacao = setores.stream().mapToInt(Setor::capacidade).sum();
        BigDecimal taxa = pedido.taxaConveniencia() == null ? TAXA_PADRAO : pedido.taxaConveniencia();
        return new Show(pedido.id(), pedido.nome(), pedido.local(), pedido.abertura(), pedido.inicio(), lotacao,
                Show.cotaMeiaPara(lotacao), taxa);
    }

    private static Map<String, Lugar> lugaresNumerados(List<Setor> setores) {
        Map<String, Lugar> lugares = new LinkedHashMap<>();
        setores.stream().filter(s -> s.tipo() == TipoSetor.NUMERADO).forEach(setor -> {
            for (Bloco bloco : setor.blocos()) {
                for (int fila = 1; fila <= bloco.filas(); fila++) {
                    String nomeFila = Setor.nomeFila(bloco.nome(), fila);
                    for (int numero = 1; numero <= bloco.lugaresPorFila(); numero++) {
                        String id = setor.idLugar(nomeFila, numero);
                        lugares.put(id, Lugar.disponivel(id, setor.setorId(), nomeFila, numero));
                    }
                }
            }
        });
        return lugares;
    }

    private void publicar(Show show, List<Setor> setores, Map<String, Lugar> lugares) {
        Instant agora = relogio.instant();
        List<Mudanca> referencia = new ArrayList<>();
        referencia.add(Mudanca.de(Entidade.SHOW, show.showId(), 1, show, agora));
        setores.forEach(setor -> referencia.add(Mudanca.de(Entidade.SETOR, setor.setorId(), 1, setor, agora)));
        bomba.publicarAgora(referencia);

        List<Mudanca> lote = new ArrayList<>(LOTE);
        for (Lugar lugar : lugares.values()) {
            lote.add(Mudanca.de(lugar, agora));
            if (lote.size() == LOTE) {
                bomba.publicarAgora(lote);
                lote = new ArrayList<>(LOTE);
            }
        }
        if (!lote.isEmpty()) {
            bomba.publicarAgora(lote);
        }
    }

    private void carregarNaGrade(Show show, List<Setor> setores, Map<String, Lugar> lugares) {
        for (Setor setor : setores) {
            grade.contadores().set(setor.setorId(), ContadorSetor.inicial(setor.setorId(), setor.capacidade()));
        }
        grade.cotas().set(show.showId(), new CotaShow(show.showId(), 0, show.cotaMeia()));
        Map<String, Lugar> lote = new LinkedHashMap<>();
        for (Map.Entry<String, Lugar> lugar : lugares.entrySet()) {
            lote.put(lugar.getKey(), lugar.getValue());
            if (lote.size() == LOTE) {
                grade.lugares().putAll(lote);
                lote.clear();
            }
        }
        grade.lugares().putAll(lote);
        // Sectors and show last: a buyer only sees the show once every seat is in the grid.
        setores.forEach(setor -> grade.setores().put(setor.setorId(), setor));
        grade.shows().put(show.showId(), show);
    }
}
