package br.pucminas.martelo.teste;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

/** A plain socket that shakes hands and then neither answers pings nor reads what arrives. */
public final class ClienteCru implements AutoCloseable {

    private static final int FIM_E_TEXTO = 0x81;
    private static final int MASCARADO = 0x80;

    private final Socket socket = new Socket();

    public ClienteCru(InstanciaDeTeste instancia, String tiquete) throws IOException {
        socket.setReceiveBufferSize(4096);
        socket.connect(new InetSocketAddress("localhost", instancia.porta()));
        escrever(("""
                GET /ws?ticket=%s HTTP/1.1\r
                Host: localhost\r
                Upgrade: websocket\r
                Connection: Upgrade\r
                Origin: %s\r
                Sec-WebSocket-Key: dGhlIHNhbXBsZSBub25jZQ==\r
                Sec-WebSocket-Version: 13\r
                Sec-WebSocket-Protocol: martelo.v1\r
                \r
                """).formatted(tiquete, ClienteDeTeste.ORIGEM).getBytes(StandardCharsets.US_ASCII));
        String resposta = lerCabecalhos();
        if (!resposta.startsWith("HTTP/1.1 101")) {
            throw new IllegalStateException(resposta);
        }
    }

    /** One masked text frame of up to 125 bytes; the mask is zero, so the text goes as it is. */
    public void enviar(String texto) throws IOException {
        byte[] bytes = texto.getBytes(StandardCharsets.UTF_8);
        if (bytes.length > 125) {
            throw new IllegalArgumentException("mensagem grande demais para um quadro curto");
        }
        ByteArrayOutputStream quadro = new ByteArrayOutputStream();
        quadro.write(FIM_E_TEXTO);
        quadro.write(MASCARADO | bytes.length);
        quadro.writeBytes(new byte[4]);
        quadro.writeBytes(bytes);
        escrever(quadro.toByteArray());
    }

    private void escrever(byte[] bytes) throws IOException {
        socket.getOutputStream().write(bytes);
        socket.getOutputStream().flush();
    }

    private String lerCabecalhos() throws IOException {
        StringBuilder texto = new StringBuilder();
        while (texto.indexOf("\r\n\r\n") < 0) {
            int lido = socket.getInputStream().read();
            if (lido < 0) {
                break;
            }
            texto.append((char) lido);
        }
        return texto.toString();
    }

    @Override
    public void close() throws IOException {
        socket.close();
    }
}
