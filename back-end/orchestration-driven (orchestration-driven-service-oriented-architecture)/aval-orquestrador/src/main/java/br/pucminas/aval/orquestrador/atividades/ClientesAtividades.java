package br.pucminas.aval.orquestrador.atividades;

import br.pucminas.aval.api.clientes.ClienteCadastrado;
import br.pucminas.aval.api.clientes.DadosCliente;
import br.pucminas.aval.api.clientes.ResultadoIdentidade;
import io.temporal.activity.ActivityInterface;

import java.util.UUID;

/** Contract between the orchestrator and Clientes (section 8.3). */
@ActivityInterface
public interface ClientesAtividades {

    ClienteCadastrado cadastrar(DadosCliente dados);

    ResultadoIdentidade verificarIdentidade(UUID clienteId);
}
