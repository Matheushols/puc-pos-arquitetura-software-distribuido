package br.pucminas.volta.eventos;

import br.pucminas.volta.eventos.compras.CompraRegistrada;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Section 19.1, event contract: one JSON example per event, read and written the same way by producers and consumers. */
class ContratoDeEventosTest {

    private static final Set<String> DADOS_PESSOAIS = Set.of("cpf", "email", "chavepix", "nome", "telefone");

    @ParameterizedTest
    @EnumSource(TipoEvento.class)
    void cadaEventoDoCatalogoTemUmExemploQueOProdutorEOConsumidorLeemIgual(TipoEvento tipo) throws IOException {
        String exemplo = exemplo(tipo);

        Envelope<Evento> lido = JsonEventos.ler(exemplo);

        assertThat(lido.tipo()).isEqualTo(tipo.name());
        assertThat(lido.dados()).isInstanceOf(tipo.classe());
        assertThat(lido.chave()).isEqualTo(lido.dados().chave().toString());
        assertThat(JsonEventos.ler(JsonEventos.escrever(lido))).isEqualTo(lido);
        assertThat(JsonEventos.mapper().readTree(JsonEventos.escrever(lido)))
                .isEqualTo(JsonEventos.mapper().readTree(exemplo));
    }

    @Test
    void todoEventoDaBibliotecaEstaNoCatalogo() {
        Set<Class<?>> noCatalogo = Arrays.stream(TipoEvento.values()).map(TipoEvento::classe).collect(Collectors.toSet());

        List<String> foraDoCatalogo = new ClassFileImporter()
                .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
                .importPackages("br.pucminas.volta.eventos").stream()
                .filter(classe -> classe.isAssignableTo(Evento.class) && !classe.isInterface())
                .map(JavaClass::reflect)
                .filter(classe -> !noCatalogo.contains(classe))
                .map(Class::getSimpleName)
                .toList();

        assertThat(foraDoCatalogo).isEmpty();
    }

    @Test
    void publicarUmEventoForaDoCatalogoFalha() {
        record EventoSemCatalogo(UUID usuarioId) implements Evento {
            @Override
            public UUID chave() {
                return usuarioId;
            }
        }

        assertThatThrownBy(() -> Envelope.novo(new EventoSemCatalogo(UUID.randomUUID()), "teste", Causa.inicial(), Instant.now()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("catálogo");
    }

    @ParameterizedTest
    @EnumSource(TipoEvento.class)
    void nenhumEventoLevaDadoPessoal(TipoEvento tipo) {
        List<String> campos = Arrays.stream(tipo.classe().getRecordComponents())
                .map(campo -> campo.getName().toLowerCase())
                .filter(DADOS_PESSOAIS::contains)
                .toList();

        assertThat(campos).as("LGPD, seção 6.2").isEmpty();
    }

    @Test
    void versaoDesconhecidaNaoViraEvento() throws IOException {
        ObjectNode envelope = (ObjectNode) JsonEventos.mapper().readTree(exemplo(TipoEvento.CompraRegistrada));
        envelope.put("versao", 99);

        assertThatThrownBy(() -> JsonEventos.ler(envelope.toString()))
                .isInstanceOf(EventoIlegivelException.class)
                .hasMessageContaining("99");
    }

    @Test
    void jsonInvalidoNaoViraEvento() {
        assertThatThrownBy(() -> JsonEventos.tipoDe("{nao e json")).isInstanceOf(EventoIlegivelException.class);
        assertThatThrownBy(() -> JsonEventos.ler("[]")).isInstanceOf(EventoIlegivelException.class);
    }

    @Test
    void campoNovoOpcionalNaoQuebraQuemNaoOConhece() throws IOException {
        ObjectNode envelope = (ObjectNode) JsonEventos.mapper().readTree(exemplo(TipoEvento.CompraRegistrada));
        ((ObjectNode) envelope.get("dados")).put("cupom", "BLACKFRIDAY");

        Envelope<Evento> lido = JsonEventos.ler(envelope.toString());

        assertThat(((CompraRegistrada) lido.dados()).valor()).isEqualByComparingTo("399.90");
    }

    @Test
    void dinheiroViajaComoNumeroDecimalSemPerderCasas() throws IOException {
        Envelope<Evento> lido = JsonEventos.ler(exemplo(TipoEvento.CompraRegistrada));

        JsonNode valor = JsonEventos.mapper().readTree(JsonEventos.escrever(lido)).at("/dados/valor");

        assertThat(valor.isNumber()).isTrue();
        assertThat(valor.decimalValue()).isEqualTo(new BigDecimal("399.90"));
    }

    private static String exemplo(TipoEvento tipo) throws IOException {
        try (InputStream entrada = ContratoDeEventosTest.class.getResourceAsStream("/exemplos/" + tipo.name() + ".json")) {
            assertThat(entrada).as("exemplo de " + tipo).isNotNull();
            return new String(entrada.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
