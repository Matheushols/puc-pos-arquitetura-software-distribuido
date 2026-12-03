package br.pucminas.rango.presentation;

import br.pucminas.rango.persistence.ClienteRepository;

/**
 * Deliberate violation used by T23: a controller that skips the business layer. It lives in the
 * test sources, which the main architecture test does not import, so only T23 sees it.
 */
public class ControllerQueAcessaRepositorio {

    private final ClienteRepository clientes;

    public ControllerQueAcessaRepositorio(ClienteRepository clientes) {
        this.clientes = clientes;
    }

    public long contarClientes() {
        return clientes.count();
    }
}
