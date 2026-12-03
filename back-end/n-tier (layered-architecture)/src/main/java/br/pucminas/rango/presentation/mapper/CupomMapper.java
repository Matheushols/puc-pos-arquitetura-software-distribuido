package br.pucminas.rango.presentation.mapper;

import br.pucminas.rango.business.comando.NovoCupom;
import br.pucminas.rango.model.Cupom;
import br.pucminas.rango.presentation.dto.CupomRequest;
import br.pucminas.rango.presentation.dto.CupomResponse;

public final class CupomMapper {

    private CupomMapper() {
    }

    public static NovoCupom paraComando(CupomRequest request) {
        return new NovoCupom(request.codigo(), request.tipo(), request.valor(), request.valorMaximoDesconto(),
                request.pedidoMinimo(), request.validoAte(), request.limiteUsos());
    }

    public static CupomResponse paraResponse(Cupom cupom) {
        return new CupomResponse(cupom.getCodigo(), cupom.getTipo(), cupom.getValor(), cupom.getValorMaximoDesconto(),
                cupom.getPedidoMinimo(), cupom.getValidoAte(), cupom.getLimiteUsos(), cupom.getUsosRealizados(),
                cupom.isAtivo());
    }
}
