package br.pucminas.lastro.pipeline.filtros;

import br.pucminas.lastro.dominio.FormatoExtrato;
import br.pucminas.lastro.pipeline.mensagens.LancamentoBruto;
import br.pucminas.lastro.pipeline.nucleo.Saida;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** Producer for OFX 1.x (SGML) and 2.x (XML). Checks RN01, RN03 and RN04 before emitting. */
public final class LeitorOfx implements LeitorExtrato {

    static final String PADRAO_DATA = "yyyyMMdd";

    private final DocumentoOfx documento;
    private final CabecalhoExtrato cabecalho;

    public LeitorOfx(byte[] conteudo, IdentificacaoConta conta, int maxLancamentos) {
        FormatoExtrato formato = DetectorFormato.detectar(conteudo);
        this.documento = switch (formato) {
            case OFX_1 -> ParserOfxSgml.ler(conteudo);
            case OFX_2 -> ParserOfxXml.ler(conteudo);
            case CSV -> throw new ExtratoInvalidoException("O arquivo não é um OFX.");
        };
        Map<String, String> dadosConta = documento.conta();
        if (!conta.corresponde(dadosConta.get("BANKID"), dadosConta.get("ACCTID"))) {
            throw new ExtratoDeOutraContaException();
        }
        int quantidade = documento.transacoes().size();
        if (quantidade > maxLancamentos) {
            throw new ExtratoGrandeDemaisException(quantidade, maxLancamentos);
        }
        this.cabecalho = new CabecalhoExtrato(formato, data(dadosConta.get("DTSTART")), data(dadosConta.get("DTEND")),
                quantidade, PADRAO_DATA);
    }

    @Override
    public CabecalhoExtrato cabecalho() {
        return cabecalho;
    }

    @Override
    public void produzir(Saida<LancamentoBruto> saida) {
        List<Map<String, String>> transacoes = documento.transacoes();
        for (int i = 0; i < transacoes.size(); i++) {
            saida.emitir(bruto(i + 1, transacoes.get(i)));
        }
    }

    private static LancamentoBruto bruto(int posicao, Map<String, String> campos) {
        String historico = campos.getOrDefault("MEMO", campos.get("NAME"));
        return new LancamentoBruto(posicao, campos.get("DTPOSTED"), campos.get("TRNAMT"), historico,
                campos.get("FITID"), original(campos));
    }

    private static String original(Map<String, String> campos) {
        return campos.entrySet().stream()
                .map(campo -> campo.getKey() + "=" + campo.getValue())
                .collect(Collectors.joining("; "));
    }

    /** OFX dates are AAAAMMDDhhmmss[-3:BRT]; only the date part counts. */
    private static LocalDate data(String valor) {
        if (valor == null || valor.length() < PADRAO_DATA.length()) {
            return null;
        }
        try {
            return LocalDate.parse(valor.substring(0, PADRAO_DATA.length()), DateTimeFormatter.BASIC_ISO_DATE);
        } catch (RuntimeException e) {
            throw new ExtratoInvalidoException("O período declarado no extrato tem uma data inválida.", e);
        }
    }
}
