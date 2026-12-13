package br.pucminas.plantao.modelo.cifra;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

/**
 * Encrypts a column on the way to the database and decrypts it on the way back. Hibernate asks Spring for the
 * instance, so the converter receives the application's {@link Cifrador}.
 */
@Converter
public class CampoCifrado implements AttributeConverter<String, String> {

    private final Cifrador cifrador;

    public CampoCifrado(Cifrador cifrador) {
        this.cifrador = cifrador;
    }

    @Override
    public String convertToDatabaseColumn(String texto) {
        return cifrador.cifrar(texto);
    }

    @Override
    public String convertToEntityAttribute(String cifrado) {
        return cifrador.decifrar(cifrado);
    }
}
