package br.coop.sol.assistente.indexacao;

import br.coop.sol.assistente.documentos.DadosPessoais;
import br.coop.sol.assistente.documentos.Documento;
import br.coop.sol.assistente.documentos.PastaDeDocumentos;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/** Brings the index up to date with docs/. Only what changed is embedded again. */
@Service
public class Indexacao {

    private final PastaDeDocumentos pasta;
    private final Indice indice;

    Indexacao(PastaDeDocumentos pasta, Indice indice) {
        this.pasta = pasta;
        this.indice = indice;
    }

    public record Resultado(int documentos, int atualizados, int removidos, List<String> recusados) {
    }

    public synchronized Resultado indexar() {
        List<Documento> documentos = pasta.indexaveis();
        List<String> recusados = documentos.stream().filter(d -> !DadosPessoais.encontrados(d.corpo()).isEmpty())
                .map(Documento::caminho).toList();
        Map<String, String> anteriores = indice.resumos();
        Set<String> sobraram = new HashSet<>(anteriores.keySet());
        int atualizados = 0;
        int total = 0;
        for (Documento documento : documentos) {
            if (recusados.contains(documento.caminho())) {
                continue;
            }
            total++;
            sobraram.remove(documento.caminho());
            List<Trecho> trechos = DivisorDeTrechos.dividir(documento);
            String resumo = resumo(trechos);
            if (!resumo.equals(anteriores.get(documento.caminho()))) {
                indice.substituir(documento.caminho(), resumo, trechos);
                atualizados++;
            }
        }
        sobraram.forEach(indice::remover);
        return new Resultado(total, atualizados, sobraram.size(), recusados);
    }

    /** Over the passages, not the file: a change in how documents are divided also has to update the index. */
    private static String resumo(List<Trecho> trechos) {
        String texto = trechos.stream().map(Trecho::comContexto).collect(Collectors.joining("\0"));
        try {
            return HexFormat.of().formatHex(
                    MessageDigest.getInstance("SHA-256").digest(texto.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException erro) {
            throw new IllegalStateException(erro);
        }
    }
}
