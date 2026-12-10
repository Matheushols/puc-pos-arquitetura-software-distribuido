package br.pucminas.plateia.unidade.portaria;

import br.pucminas.plateia.modelo.Ingresso;
import br.pucminas.plateia.modelo.Mudanca;
import br.pucminas.plateia.modelo.TipoIngresso;
import br.pucminas.plateia.unidade.bomba.PublicadorMudancas;
import br.pucminas.plateia.unidade.grade.Grade;
import br.pucminas.plateia.unidade.grade.UtilizarIngressoProcessor;
import br.pucminas.plateia.unidade.privacidade.CifradorCpf;
import br.pucminas.plateia.unidade.privacidade.Cpf;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

/** RF10: validates the signature, then marks the ticket used on its owner partition (RN13, T21). */
public class ServicoPortaria {

    private final Grade grade;
    private final AssinadorQr assinador;
    private final CifradorCpf cifrador;
    private final PublicadorMudancas bomba;
    private final Clock relogio;

    public ServicoPortaria(Grade grade, AssinadorQr assinador, CifradorCpf cifrador, PublicadorMudancas bomba,
                           Clock relogio) {
        this.grade = grade;
        this.assinador = assinador;
        this.cifrador = cifrador;
        this.bomba = bomba;
        this.relogio = relogio;
    }

    public ResultadoEntrada validar(String qr) {
        Optional<AssinadorQr.Conteudo> conteudo = qr == null ? Optional.empty() : assinador.ler(qr);
        if (conteudo.isEmpty()) {
            return ResultadoEntrada.recusada(ResultadoEntrada.Motivo.QR_INVALIDO);
        }
        Instant agora = relogio.instant();
        UtilizarIngressoProcessor.Resultado resultado = grade.ingressos()
                .executeOnKey(conteudo.get().codigo(), new UtilizarIngressoProcessor(agora));
        Ingresso ingresso = resultado.ingresso();
        if (ingresso == null || !ingresso.lugarId().equals(conteudo.get().lugarId())) {
            return ResultadoEntrada.recusada(ResultadoEntrada.Motivo.INGRESSO_NAO_ENCONTRADO);
        }
        if (!resultado.liberado()) {
            return new ResultadoEntrada(false, ResultadoEntrada.Motivo.JA_UTILIZADO, ingresso.codigo(),
                    ingresso.setorId(), ingresso.lugarId(), ingresso.tipo(), null, null, ingresso.utilizadoEm());
        }
        bomba.publicar(List.of(Mudanca.de(ingresso, agora)));
        boolean meia = ingresso.tipo() == TipoIngresso.MEIA;
        return new ResultadoEntrada(true, null, ingresso.codigo(), ingresso.setorId(), ingresso.lugarId(),
                ingresso.tipo(), meia, meia ? Cpf.mascarar(cifrador.decifrar(ingresso.cpfCifrado())) : null,
                ingresso.utilizadoEm());
    }
}
