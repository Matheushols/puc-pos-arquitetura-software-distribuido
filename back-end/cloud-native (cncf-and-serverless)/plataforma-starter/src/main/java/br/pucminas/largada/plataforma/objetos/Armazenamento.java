package br.pucminas.largada.plataforma.objetos;

import br.pucminas.largada.plataforma.PlataformaProperties;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.http.urlconnection.UrlConnectionHttpClient;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3Configuration;
import software.amazon.awssdk.services.s3.model.BucketAlreadyOwnedByYouException;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;
import software.amazon.awssdk.services.s3.model.S3Exception;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

import java.net.URI;
import java.time.Duration;

/**
 * Photos and PDFs in SeaweedFS, through the S3 API (section 8.3). The files go straight between the client and the
 * storage with signed URLs: the services only sign.
 */
public class Armazenamento implements AutoCloseable {

    private final S3Client cliente;
    private final S3Presigner assinador;

    private Armazenamento(S3Client cliente, S3Presigner assinador) {
        this.cliente = cliente;
        this.assinador = assinador;
    }

    public static Armazenamento criar(PlataformaProperties.S3 config) {
        StaticCredentialsProvider credenciais = StaticCredentialsProvider.create(
                AwsBasicCredentials.create(config.chave(), config.segredo()));
        S3Configuration caminho = S3Configuration.builder().pathStyleAccessEnabled(true).build();
        S3Client cliente = S3Client.builder()
                .endpointOverride(URI.create(config.url()))
                .region(Region.US_EAST_1)
                .credentialsProvider(credenciais)
                .serviceConfiguration(caminho)
                .httpClientBuilder(UrlConnectionHttpClient.builder().connectionTimeout(Duration.ofSeconds(2)))
                .build();
        S3Presigner assinador = S3Presigner.builder()
                .endpointOverride(URI.create(enderecoPublico(config)))
                .region(Region.US_EAST_1)
                .credentialsProvider(credenciais)
                .serviceConfiguration(caminho)
                .build();
        return new Armazenamento(cliente, assinador);
    }

    public void garantirBalde(String balde) {
        try {
            cliente.createBucket(b -> b.bucket(balde));
        } catch (BucketAlreadyOwnedByYouException jaExiste) {
            // Every replica tries at startup.
        } catch (S3Exception erro) {
            if (erro.statusCode() != 409) {
                throw erro;
            }
        }
    }

    public void colocar(String balde, String chave, byte[] conteudo, String tipo) {
        cliente.putObject(p -> p.bucket(balde).key(chave).contentType(tipo), RequestBody.fromBytes(conteudo));
    }

    public byte[] ler(String balde, String chave) {
        return cliente.getObjectAsBytes(g -> g.bucket(balde).key(chave)).asByteArray();
    }

    public boolean existe(String balde, String chave) {
        try {
            cliente.headObject(h -> h.bucket(balde).key(chave));
            return true;
        } catch (NoSuchKeyException naoExiste) {
            return false;
        } catch (S3Exception erro) {
            if (erro.statusCode() == 404) {
                return false;
            }
            throw erro;
        }
    }

    public void apagar(String balde, String chave) {
        cliente.deleteObject(d -> d.bucket(balde).key(chave));
    }

    public String urlParaEnviar(String balde, String chave, String tipo, Duration validade) {
        return assinador.presignPutObject(p -> p.signatureDuration(validade)
                .putObjectRequest(o -> o.bucket(balde).key(chave).contentType(tipo))).url().toString();
    }

    public String urlParaLer(String balde, String chave, Duration validade) {
        return assinador.presignGetObject(p -> p.signatureDuration(validade)
                .getObjectRequest(o -> o.bucket(balde).key(chave))).url().toString();
    }

    @Override
    public void close() {
        cliente.close();
        assinador.close();
    }

    /** Inside the cluster nobody opens a signed address, so without a public one the internal one serves. */
    private static String enderecoPublico(PlataformaProperties.S3 config) {
        return config.urlPublica() == null || config.urlPublica().isBlank() ? config.url() : config.urlPublica();
    }
}
