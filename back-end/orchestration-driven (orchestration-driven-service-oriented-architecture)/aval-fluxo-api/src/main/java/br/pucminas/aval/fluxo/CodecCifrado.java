package br.pucminas.aval.fluxo;

import br.pucminas.aval.comum.seguranca.Cifrador;
import com.google.protobuf.ByteString;
import io.temporal.api.common.v1.Payload;
import io.temporal.common.converter.CodecDataConverter;
import io.temporal.common.converter.DataConverter;
import io.temporal.common.converter.DefaultDataConverter;
import io.temporal.payload.codec.PayloadCodec;
import io.temporal.payload.codec.PayloadCodecException;

import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.List;

/**
 * Encrypts every input and output (workflow, activities, signals, queries) before it reaches the Temporal server
 * (section 17): the history keeps the sequence of steps and the decisions, but the CPF, income and PIX key in it are
 * unreadable without the key. The panel shows the encrypted payloads; reading them needs a codec server (section 25).
 */
public final class CodecCifrado implements PayloadCodec {

    static final String ENCODING = "binary/aes-256-gcm";
    private static final String CHAVE_ENCODING = "encoding";

    private final Cifrador cifrador;

    public CodecCifrado(Cifrador cifrador) {
        this.cifrador = cifrador;
    }

    /** The data converter both sides must use: same secret, or nothing reads. */
    public static DataConverter conversor(String segredo) {
        return new CodecDataConverter(DefaultDataConverter.newDefaultInstance(),
                Collections.singletonList(new CodecCifrado(new Cifrador(segredo))));
    }

    @Override
    public List<Payload> encode(List<Payload> payloads) {
        return payloads.stream().map(this::cifrar).toList();
    }

    @Override
    public List<Payload> decode(List<Payload> payloads) {
        return payloads.stream().map(this::decifrar).toList();
    }

    private Payload cifrar(Payload payload) {
        return Payload.newBuilder()
                .putMetadata(CHAVE_ENCODING, ByteString.copyFrom(ENCODING, StandardCharsets.UTF_8))
                .setData(ByteString.copyFrom(cifrador.cifrar(payload.toByteArray())))
                .build();
    }

    private Payload decifrar(Payload payload) {
        ByteString encoding = payload.getMetadataOrDefault(CHAVE_ENCODING, ByteString.EMPTY);
        if (!ENCODING.equals(encoding.toString(StandardCharsets.UTF_8))) {
            return payload;
        }
        try {
            return Payload.parseFrom(cifrador.decifrar(payload.getData().toByteArray()));
        } catch (Exception e) {
            throw new PayloadCodecException(e);
        }
    }
}
