package br.pucminas.lastro.pipeline.filtros;

import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.xml.sax.SAXException;
import org.xml.sax.helpers.DefaultHandler;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * OFX 2.x is XML, so it goes through a parser hardened against XXE: no DOCTYPE at all, no
 * external entities, no external DTD (OWASP XXE Prevention Cheat Sheet).
 */
final class ParserOfxXml {

    private ParserOfxXml() {
    }

    static DocumentoOfx ler(byte[] conteudo) {
        Document documento = analisar(conteudo);
        Map<String, String> conta = new LinkedHashMap<>();
        conta.putAll(folhas(primeiro(documento, "BANKACCTFROM")));
        Element lista = primeiro(documento, "BANKTRANLIST");
        conta.putAll(folhas(lista));

        List<Map<String, String>> transacoes = new ArrayList<>();
        NodeList elementos = documento.getElementsByTagName("STMTTRN");
        for (int i = 0; i < elementos.getLength(); i++) {
            transacoes.add(folhas((Element) elementos.item(i)));
        }
        return new DocumentoOfx(conta, transacoes);
    }

    private static Document analisar(byte[] conteudo) {
        try {
            return construtorSeguro().parse(new ByteArrayInputStream(conteudo));
        } catch (SAXException | IOException e) {
            throw new ExtratoInvalidoException("O arquivo OFX 2.x não é um XML aceito.", e);
        }
    }

    static DocumentBuilder construtorSeguro() {
        try {
            DocumentBuilderFactory fabrica = DocumentBuilderFactory.newInstance();
            fabrica.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            fabrica.setFeature("http://xml.org/sax/features/external-general-entities", false);
            fabrica.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
            fabrica.setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false);
            fabrica.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            fabrica.setXIncludeAware(false);
            fabrica.setExpandEntityReferences(false);
            DocumentBuilder construtor = fabrica.newDocumentBuilder();
            construtor.setErrorHandler(new DefaultHandler());
            return construtor;
        } catch (ParserConfigurationException e) {
            throw new IllegalStateException("Parser XML sem suporte às proteções contra XXE", e);
        }
    }

    private static Element primeiro(Document documento, String tag) {
        NodeList encontrados = documento.getElementsByTagName(tag);
        return encontrados.getLength() == 0 ? null : (Element) encontrados.item(0);
    }

    /** Direct children that hold only text. */
    private static Map<String, String> folhas(Element pai) {
        Map<String, String> valores = new LinkedHashMap<>();
        if (pai == null) {
            return valores;
        }
        for (Node filho = pai.getFirstChild(); filho != null; filho = filho.getNextSibling()) {
            if (filho instanceof Element elemento && elemento.getElementsByTagName("*").getLength() == 0) {
                valores.put(elemento.getTagName(), elemento.getTextContent().strip());
            }
        }
        return valores;
    }
}
