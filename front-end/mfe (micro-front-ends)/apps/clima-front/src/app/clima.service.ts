import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import {
  BehaviorSubject,
  Observable,
  catchError,
  map,
  of,
  scan,
  startWith,
  switchMap,
  timeout,
  timer,
} from 'rxjs';
import { EstadoDaPrevisao, Previsao } from './previsao';

const cidadeInicial = 'Belo Horizonte';
// Open-Meteo refreshes current conditions every 15 minutes; the service caches for 10.
const intervaloDeAtualizacaoMs = 10 * 60_000;
const tempoLimiteMs = 10_000;

@Injectable({ providedIn: 'root' })
export class ClimaService {
  private readonly http = inject(HttpClient);
  private readonly cidade = new BehaviorSubject(cidadeInicial);

  /** Each new city restarts the polling; the last good reading survives a failure. */
  readonly estado$: Observable<EstadoDaPrevisao> = this.cidade.pipe(
    switchMap((cidade) =>
      timer(0, intervaloDeAtualizacaoMs).pipe(switchMap(() => this.buscar(cidade))),
    ),
    scan(
      (anterior: EstadoDaPrevisao, atual: EstadoDaPrevisao) =>
        atual.situacao === 'pronto' ? atual : { ...atual, previsao: anterior.previsao },
      { situacao: 'carregando', previsao: null },
    ),
  );

  trocarCidade(cidade: string): void {
    this.cidade.next(cidade);
  }

  private buscar(cidade: string): Observable<EstadoDaPrevisao> {
    return this.http.get<Previsao>('/api/clima', { params: { cidade } }).pipe(
      timeout(tempoLimiteMs),
      map((previsao): EstadoDaPrevisao => ({ situacao: 'pronto', previsao })),
      catchError((erro: unknown) =>
        of<EstadoDaPrevisao>(
          erro instanceof HttpErrorResponse && erro.status === 404
            ? { situacao: 'nao-encontrada', previsao: null, cidade }
            : { situacao: 'erro', previsao: null },
        ),
      ),
      startWith<EstadoDaPrevisao>({ situacao: 'carregando', previsao: null }),
    );
  }
}
