package br.pucminas.rotaviva.central.canal;

import br.pucminas.rotaviva.central.v1.MensagemCentral;
import br.pucminas.rotaviva.plataforma.fluxo.FluxoDoAssinante;

/** One open Canal call of a driver's app: what the center sends goes out through it. */
public final class Sessao {

    private final long motoristaId;
    private final FluxoDoAssinante<MensagemCentral> saida;
    private volatile int veiculoId;

    public Sessao(long motoristaId, FluxoDoAssinante<MensagemCentral> saida) {
        this.motoristaId = motoristaId;
        this.saida = saida;
    }

    public long motoristaId() {
        return motoristaId;
    }

    public int veiculoId() {
        return veiculoId;
    }

    void identificar(int veiculo) {
        this.veiculoId = veiculo;
    }

    public boolean identificada() {
        return veiculoId != 0;
    }

    public void enviar(MensagemCentral mensagem) {
        saida.enviar(mensagem);
    }

    public boolean aberta() {
        return !saida.encerrado();
    }

    public void substituida() {
        saida.concluir();
    }

    FluxoDoAssinante<MensagemCentral> saida() {
        return saida;
    }
}
