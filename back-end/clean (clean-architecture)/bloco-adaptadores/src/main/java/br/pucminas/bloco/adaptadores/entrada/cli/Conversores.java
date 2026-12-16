package br.pucminas.bloco.adaptadores.entrada.cli;

import br.pucminas.bloco.entidades.Competencia;
import br.pucminas.bloco.entidades.CondominioId;
import picocli.CommandLine.ITypeConverter;
import picocli.CommandLine.TypeConversionException;

import java.util.Locale;

/** Format errors stay in the adapter (section 16): picocli prints them with the usage and exits with 2. */
final class Conversores {

    private Conversores() {
    }

    static final class DeCondominio implements ITypeConverter<CondominioId> {
        @Override
        public CondominioId convert(String texto) {
            try {
                return new CondominioId(texto);
            } catch (IllegalArgumentException e) {
                throw new TypeConversionException("condomínio inválido: " + texto);
            }
        }
    }

    static final class DeCompetencia implements ITypeConverter<Competencia> {
        @Override
        public Competencia convert(String texto) {
            try {
                return Competencia.de(texto);
            } catch (RuntimeException e) {
                throw new TypeConversionException("competência inválida (use aaaa-mm): " + texto);
            }
        }
    }

    static final class DeFormato implements ITypeConverter<ApresentadorInadimplenciaTexto.Formato> {
        @Override
        public ApresentadorInadimplenciaTexto.Formato convert(String texto) {
            try {
                return ApresentadorInadimplenciaTexto.Formato.valueOf(texto.toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException e) {
                throw new TypeConversionException("formato inválido (tabela ou csv): " + texto);
            }
        }
    }
}
