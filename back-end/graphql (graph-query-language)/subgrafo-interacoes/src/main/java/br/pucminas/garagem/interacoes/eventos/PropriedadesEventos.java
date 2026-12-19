package br.pucminas.garagem.interacoes.eventos;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @param consumidor name inside the consumer group: what it read and did not confirm is its own to resume
 * @param espera how long each read waits for new events
 */
@ConfigurationProperties("garagem.eventos")
record PropriedadesEventos(boolean ativo, String consumidor, Duration espera) {
}
