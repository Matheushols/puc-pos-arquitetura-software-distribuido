package br.pucminas.garagem.plataforma.paginacao;

import java.math.BigInteger;
import java.util.Optional;
import java.util.UUID;

/** Public ids of the graph: a prefix per type and the UUID in base 62, such as {@code an_7Hq2}. */
public enum Id {

    ANUNCIO("an_"),
    VENDEDOR("ve_"),
    PROPOSTA("pr_"),
    PERGUNTA("pe_");

    private static final String ALFABETO = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz";
    private static final BigInteger BASE = BigInteger.valueOf(ALFABETO.length());
    private static final int BITS_DO_UUID = 128;
    private static final int MAXIMO_DE_DIGITOS = 22;

    private final String prefixo;

    Id(String prefixo) {
        this.prefixo = prefixo;
    }

    public String publicar(UUID uuid) {
        BigInteger numero = new BigInteger(uuid.toString().replace("-", ""), 16);
        StringBuilder digitos = new StringBuilder();
        do {
            BigInteger[] partes = numero.divideAndRemainder(BASE);
            digitos.append(ALFABETO.charAt(partes[1].intValue()));
            numero = partes[0];
        } while (numero.signum() > 0);
        return prefixo + digitos.reverse();
    }

    /** Empty for anything that is not an id of this type: to the client, it simply does not exist. */
    public Optional<UUID> ler(String publico) {
        if (publico == null || !publico.startsWith(prefixo)) {
            return Optional.empty();
        }
        String digitos = publico.substring(prefixo.length());
        if (digitos.isEmpty() || digitos.length() > MAXIMO_DE_DIGITOS) {
            return Optional.empty();
        }
        BigInteger numero = BigInteger.ZERO;
        for (char digito : digitos.toCharArray()) {
            int valor = ALFABETO.indexOf(digito);
            if (valor < 0) {
                return Optional.empty();
            }
            numero = numero.multiply(BASE).add(BigInteger.valueOf(valor));
        }
        if (numero.bitLength() > BITS_DO_UUID) {
            return Optional.empty();
        }
        return Optional.of(new UUID(numero.shiftRight(Long.SIZE).longValue(), numero.longValue()));
    }
}
