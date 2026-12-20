package br.pucminas.balcao.estoque.comandos;

/**
 * What one store has of one product (RN05). The physical stock is a copy of the monolith's; the reservations of the
 * app belong here.
 */
public record SaldoLoja(String sku, int lojaId, int fisico, int reservadoApp, int reservadoLegado, int seguranca,
                        long versaoCdc, long versao) {

    /** Negative when the till sold more than the safety unit covers (section 10.4). */
    public int disponivel() {
        return fisico - reservadoApp - reservadoLegado - seguranca;
    }

    public int disponivelParaOApp() {
        return Math.max(0, disponivel());
    }

    public boolean atende(int quantidade) {
        return quantidade <= disponivel();
    }

    public SaldoLoja reservar(int quantidade) {
        if (!atende(quantidade)) {
            throw new IllegalStateException("Sem disponível para reservar.");
        }
        return comReservadoApp(reservadoApp + quantidade);
    }

    public SaldoLoja devolver(int quantidade) {
        return comReservadoApp(reservadoApp - quantidade);
    }

    /** A change of the monolith older than the last one applied is a late event and is ignored (T18). */
    public boolean jaViu(long versaoDoEvento) {
        return versaoDoEvento <= versaoCdc;
    }

    public SaldoLoja comEstoqueDoLegado(int novoFisico, int novoReservadoLegado, long versaoDoEvento) {
        return new SaldoLoja(sku, lojaId, novoFisico, reservadoApp, novoReservadoLegado, seguranca, versaoDoEvento, versao);
    }

    private SaldoLoja comReservadoApp(int novo) {
        return new SaldoLoja(sku, lojaId, fisico, novo, reservadoLegado, seguranca, versaoCdc, versao);
    }
}
