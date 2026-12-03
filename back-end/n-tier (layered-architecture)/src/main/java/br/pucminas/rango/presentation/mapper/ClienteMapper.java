package br.pucminas.rango.presentation.mapper;

import br.pucminas.rango.business.comando.NovoCliente;
import br.pucminas.rango.business.comando.NovoEndereco;
import br.pucminas.rango.model.Cliente;
import br.pucminas.rango.model.Endereco;
import br.pucminas.rango.presentation.dto.ClienteRequest;
import br.pucminas.rango.presentation.dto.ClienteResponse;
import br.pucminas.rango.presentation.dto.EnderecoRequest;
import br.pucminas.rango.presentation.dto.EnderecoResponse;

public final class ClienteMapper {

    private ClienteMapper() {
    }

    public static NovoCliente paraComando(ClienteRequest request) {
        return new NovoCliente(request.nome().strip(), request.email(), request.telefone());
    }

    public static NovoEndereco paraComando(EnderecoRequest request) {
        return new NovoEndereco(request.apelido().strip(), request.logradouro().strip(), request.numero().strip(),
                request.bairro().strip(), request.cidade().strip(), request.cep(), request.latitude(),
                request.longitude());
    }

    public static ClienteResponse paraResponse(Cliente cliente) {
        return new ClienteResponse(cliente.getId(), cliente.getNome(), cliente.getEmail(), cliente.getTelefone());
    }

    public static EnderecoResponse paraResponse(Endereco endereco) {
        return new EnderecoResponse(endereco.getId(), endereco.getApelido(), endereco.getLogradouro(),
                endereco.getNumero(), endereco.getBairro(), endereco.getCidade(), endereco.getCep(),
                endereco.getLocalizacao().getLatitude(), endereco.getLocalizacao().getLongitude());
    }
}
