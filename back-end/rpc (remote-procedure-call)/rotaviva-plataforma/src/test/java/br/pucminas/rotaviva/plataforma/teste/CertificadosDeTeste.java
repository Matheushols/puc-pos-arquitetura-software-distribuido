package br.pucminas.rotaviva.plataforma.teste;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.io.Writer;
import java.math.BigInteger;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.PrivateKey;
import java.security.cert.X509Certificate;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.concurrent.atomic.AtomicLong;

import javax.security.auth.x500.X500Principal;

import org.bouncycastle.asn1.x509.BasicConstraints;
import org.bouncycastle.asn1.x509.Extension;
import org.bouncycastle.asn1.x509.GeneralName;
import org.bouncycastle.asn1.x509.GeneralNames;
import org.bouncycastle.cert.jcajce.JcaX509CertificateConverter;
import org.bouncycastle.cert.jcajce.JcaX509v3CertificateBuilder;
import org.bouncycastle.openssl.jcajce.JcaPEMWriter;
import org.bouncycastle.openssl.jcajce.JcaPKCS8Generator;
import org.bouncycastle.operator.OperatorCreationException;
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder;

/** A throwaway certificate authority, like docker/certs/gerar.sh, for the mutual TLS tests. */
public final class CertificadosDeTeste {

    /** PEM files of one identity. */
    public record Identidade(Path certificado, Path chave) {
    }

    private static final AtomicLong SERIAL = new AtomicLong(System.currentTimeMillis());

    private final Path pasta;
    private final KeyPair chavesDaCa;
    private final X509Certificate certificadoDaCa;

    private CertificadosDeTeste(Path pasta) {
        this.pasta = pasta;
        this.chavesDaCa = novoParDeChaves();
        this.certificadoDaCa = assinar(new X500Principal("CN=Rota Viva CA de teste"), chavesDaCa, null, true);
        escreverPem(pasta.resolve("ca.crt"), certificadoDaCa);
    }

    public static CertificadosDeTeste em(Path pasta) {
        return new CertificadosDeTeste(pasta);
    }

    public Path ca() {
        return pasta.resolve("ca.crt");
    }

    /** Issues a certificate signed by this authority, with the name as CN and as DNS subject alternative name. */
    public Identidade emitir(String nome) {
        return emitir(nome, nome);
    }

    /** Issues a certificate whose DNS subject alternative name differs from the CN (a service at localhost). */
    public Identidade emitir(String nome, String nomeDns) {
        KeyPair chaves = novoParDeChaves();
        X509Certificate certificado = assinar(new X500Principal("CN=" + nome), chaves, nomeDns, false);
        Path arquivoCertificado = pasta.resolve(nome + ".crt");
        Path arquivoChave = pasta.resolve(nome + ".key");
        escreverPem(arquivoCertificado, certificado);
        escreverChave(arquivoChave, chaves.getPrivate());
        return new Identidade(arquivoCertificado, arquivoChave);
    }

    /** A certificate from another authority, that the services must refuse. */
    public static Identidade autoassinado(Path pasta, String nome) {
        CertificadosDeTeste outra = new CertificadosDeTeste(pasta.resolve("outra-ca"));
        return outra.emitir(nome);
    }

    private X509Certificate assinar(X500Principal sujeito, KeyPair chaves, String nomeDns, boolean autoridade) {
        Instant agora = Instant.now();
        X500Principal emissor = autoridade ? sujeito : certificadoDaCa.getSubjectX500Principal();
        PrivateKey chaveQueAssina = autoridade ? chaves.getPrivate() : chavesDaCa.getPrivate();
        try {
            JcaX509v3CertificateBuilder construtor = new JcaX509v3CertificateBuilder(emissor,
                    BigInteger.valueOf(SERIAL.incrementAndGet()), Date.from(agora.minus(Duration.ofHours(1))),
                    Date.from(agora.plus(Duration.ofDays(1))), sujeito, chaves.getPublic());
            construtor.addExtension(Extension.basicConstraints, true, new BasicConstraints(autoridade));
            if (nomeDns != null) {
                construtor.addExtension(Extension.subjectAlternativeName, false,
                        new GeneralNames(new GeneralName(GeneralName.dNSName, nomeDns)));
            }
            return new JcaX509CertificateConverter().getCertificate(
                    construtor.build(new JcaContentSignerBuilder("SHA256withRSA").build(chaveQueAssina)));
        } catch (GeneralSecurityException | OperatorCreationException | IOException e) {
            throw new IllegalStateException("certificado de teste nao gerado", e);
        }
    }

    private static KeyPair novoParDeChaves() {
        try {
            KeyPairGenerator gerador = KeyPairGenerator.getInstance("RSA");
            gerador.initialize(2048);
            return gerador.generateKeyPair();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void escreverPem(Path arquivo, Object objeto) {
        try {
            Files.createDirectories(arquivo.getParent());
            try (Writer escritor = Files.newBufferedWriter(arquivo); JcaPEMWriter pem = new JcaPEMWriter(escritor)) {
                pem.writeObject(objeto);
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static void escreverChave(Path arquivo, PrivateKey chave) {
        try {
            escreverPem(arquivo, new JcaPKCS8Generator(chave, null).generate());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
