import type { AddressInfo } from 'node:net';
import type { Server } from 'node:http';
import { afterAll, beforeAll, describe, expect, it } from 'vitest';
import { criarAplicacao } from './aplicacao.ts';

let servidor: Server;
let endereco: string;

beforeAll(async () => {
  servidor = criarAplicacao().listen(0);
  await new Promise((resolver) => servidor.once('listening', resolver));
  endereco = `http://localhost:${(servidor.address() as AddressInfo).port}`;
});

afterAll(() => {
  servidor.close();
});

function enviar(caminho: string, corpo: Uint8Array<ArrayBuffer>) {
  return fetch(`${endereco}${caminho}`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/octet-stream' },
    body: corpo,
  });
}

describe('servidor de medição', () => {
  it('converte em cinza e informa o tempo de calculo', async () => {
    const resposta = await enviar('/processar/cinza?largura=1&altura=1', new Uint8Array([255, 0, 0, 255]));
    expect(resposta.status).toBe(200);
    expect(resposta.headers.get('server-timing')).toMatch(/^calculo;dur=/);
    expect([...new Uint8Array(await resposta.arrayBuffer())]).toEqual([77, 77, 77, 255]);
  });

  it('devolve a paleta em json', async () => {
    const pixels = new Uint8Array([0, 0, 255, 255, 0, 0, 255, 255]);
    const resposta = await enviar('/processar/paleta?largura=2&altura=1&cores=2', pixels);
    expect(await resposta.json()).toEqual({ paleta: [0, 0, 255, 2, 0, 0, 255, 0] });
  });

  it('recusa corpo com tamanho que nao bate com as dimensoes', async () => {
    const resposta = await enviar('/processar/cinza?largura=2&altura=2', new Uint8Array(4));
    expect(resposta.status).toBe(400);
  });

  it('recusa operacao desconhecida', async () => {
    const resposta = await enviar('/processar/girar?largura=1&altura=1', new Uint8Array(4));
    expect(resposta.status).toBe(400);
  });
});
