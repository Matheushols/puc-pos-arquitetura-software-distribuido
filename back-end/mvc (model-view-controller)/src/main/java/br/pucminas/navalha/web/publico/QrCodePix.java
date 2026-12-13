package br.pucminas.navalha.web.publico;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.WriterException;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Map;

/** The simulated PIX charge as "copia e cola" text and as a QR code drawn in SVG (an image, so no th:utext). */
final class QrCodePix {

    private QrCodePix() {
    }

    static String copiaECola(String idPix, BigDecimal valor) {
        return "PIX-SIMULADO|NAVALHA|" + idPix + "|" + valor.toPlainString();
    }

    static String imagem(String conteudo) {
        try {
            BitMatrix matriz = new QRCodeWriter().encode(conteudo, BarcodeFormat.QR_CODE, 0, 0,
                    Map.of(EncodeHintType.MARGIN, 2));
            StringBuilder caminho = new StringBuilder();
            for (int y = 0; y < matriz.getHeight(); y++) {
                for (int x = 0; x < matriz.getWidth(); x++) {
                    if (matriz.get(x, y)) {
                        caminho.append('M').append(x).append(',').append(y).append("h1v1h-1z");
                    }
                }
            }
            String svg = "<svg xmlns='http://www.w3.org/2000/svg' viewBox='0 0 " + matriz.getWidth() + " "
                    + matriz.getHeight() + "' shape-rendering='crispEdges'><rect width='100%' height='100%' fill='#fff'/>"
                    + "<path d='" + caminho + "' fill='#000'/></svg>";
            return "data:image/svg+xml;base64," + Base64.getEncoder().encodeToString(svg.getBytes(StandardCharsets.UTF_8));
        } catch (WriterException e) {
            throw new IllegalStateException("QR code não gerado", e);
        }
    }
}
