package br.pucminas.aval.clientes.api;

import br.pucminas.aval.clientes.aplicacao.Cadastro;
import br.pucminas.aval.clientes.dominio.TipoDocumento;
import br.pucminas.aval.comum.erros.RegraVioladaException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.UUID;

@RestController
@Tag(name = "Clientes")
public class DocumentosController {

    /** The customer as the app identifies them; real login is out of scope (section 3.2). */
    static final String CPF_DO_CLIENTE = "X-Cliente-Cpf";
    private static final long TAMANHO_MAXIMO = 5L * 1024 * 1024;

    private final Cadastro cadastro;

    public DocumentosController(Cadastro cadastro) {
        this.cadastro = cadastro;
    }

    @PostMapping(path = "/api/v1/clientes/{clienteId}/documentos", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Envia documento e selfie (RF04)")
    public void enviar(@PathVariable UUID clienteId, @RequestHeader(CPF_DO_CLIENTE) String cpf,
                       @RequestPart("documento") MultipartFile documento,
                       @RequestPart("selfie") MultipartFile selfie) throws IOException {
        cadastro.receberDocumento(clienteId, cpf, TipoDocumento.DOCUMENTO, conteudo(documento));
        cadastro.receberDocumento(clienteId, cpf, TipoDocumento.SELFIE, conteudo(selfie));
    }

    private static byte[] conteudo(MultipartFile arquivo) throws IOException {
        if (arquivo.isEmpty() || arquivo.getSize() > TAMANHO_MAXIMO) {
            throw new RegraVioladaException("Cada arquivo precisa ter entre 1 byte e 5 MB.");
        }
        return arquivo.getBytes();
    }
}
