package br.pucminas.trilha.notificacoes.consumidores;

import br.pucminas.trilha.notificacoes.dominio.Destinatario;
import br.pucminas.trilha.notificacoes.dominio.Mensagem;
import br.pucminas.trilha.notificacoes.dominio.Textos;
import br.pucminas.trilha.notificacoes.envio.Carteiro;
import br.pucminas.trilha.notificacoes.envio.DiretorioDeUsuarios;
import br.pucminas.trilha.notificacoes.envio.NotificacoesProperties;
import br.pucminas.trilha.notificacoes.eventos.AssinaturaCobrada;
import br.pucminas.trilha.notificacoes.eventos.AssinaturaSuspensa;
import br.pucminas.trilha.notificacoes.eventos.CertificadoEmitido;
import br.pucminas.trilha.notificacoes.eventos.CertificadoRevogado;
import br.pucminas.trilha.notificacoes.eventos.CursoConcluido;
import br.pucminas.trilha.notificacoes.eventos.PagamentoFalhou;
import br.pucminas.trilha.notificacoes.eventos.Reembolsado;
import br.pucminas.trilha.notificacoes.eventos.RepasseFechado;
import br.pucminas.trilha.notificacoes.eventos.VendaAvulsaConfirmada;
import br.pucminas.trilha.plataforma.consumo.ReceptorDeEventos;
import br.pucminas.trilha.plataforma.consumo.Rotas;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import java.util.function.Function;

/** RF14: each event becomes one e-mail. Repeated events are dropped by the in-memory registry of the chassis. */
@Component
public class Ouvintes {

    private final ReceptorDeEventos receptor;
    private final DiretorioDeUsuarios diretorio;
    private final Carteiro carteiro;
    private final Rotas rotas;

    public Ouvintes(ReceptorDeEventos receptor, DiretorioDeUsuarios diretorio, Carteiro carteiro,
                    NotificacoesProperties propriedades) {
        this.receptor = receptor;
        this.diretorio = diretorio;
        this.carteiro = carteiro;
        this.rotas = Rotas.doConsumidor("notificacoes")
                .quando(AssinaturaCobrada.class, e -> para(e.alunoId(), d -> Textos.assinaturaCobrada(d, e.valor())))
                .quando(VendaAvulsaConfirmada.class, e -> para(e.alunoId(),
                        d -> Textos.vendaConfirmada(d, e.cursoId(), e.valor())))
                .quando(PagamentoFalhou.class, e -> para(e.alunoId(),
                        d -> Textos.pagamentoFalhou(d, e.tentativa(), e.motivo())))
                .quando(AssinaturaSuspensa.class, e -> para(e.alunoId(),
                        d -> Textos.assinaturaSuspensa(d, e.motivo())))
                .quando(Reembolsado.class, e -> para(e.alunoId(), d -> Textos.reembolsado(d, e.valor())))
                .quando(CursoConcluido.class, e -> para(e.alunoId(), d -> Textos.cursoConcluido(d, e.tituloCurso())))
                .quando(CertificadoEmitido.class, e -> para(e.alunoId(),
                        d -> Textos.certificadoEmitido(d, e.tituloCurso(), e.codigo(), propriedades.urlPublica())))
                .quando(CertificadoRevogado.class, e -> para(e.alunoId(),
                        d -> Textos.certificadoRevogado(d, e.codigo())))
                .quando(RepasseFechado.class, e -> para(e.instrutorId(),
                        d -> Textos.repasseFechado(d, e.competencia(), e.total())));
    }

    @KafkaListener(topics = {"assinaturas", "aprendizado", "certificados", "repasses"})
    void receber(ConsumerRecord<String, String> mensagem) {
        receptor.receber(mensagem, rotas);
    }

    private void para(String usuarioId, Function<Destinatario, Mensagem> texto) {
        carteiro.enviar(texto.apply(diretorio.buscar(usuarioId)));
    }
}
