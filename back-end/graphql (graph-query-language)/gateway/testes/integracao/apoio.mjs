import { execFile } from 'node:child_process';
import { randomBytes } from 'node:crypto';
import { readFileSync } from 'node:fs';
import path from 'node:path';
import { after } from 'node:test';
import { setTimeout as esperar } from 'node:timers/promises';
import { promisify } from 'node:util';
import { WebSocket } from 'ws';
import { DOCUMENTOS, OPERACOES, RAIZ } from '../../ferramentas/caminhos.mjs';

export const DESENVOLVIMENTO = 'http://localhost:4000/graphql';
export const PRODUCAO = 'http://localhost:4001/graphql';
const KEYCLOAK = 'http://localhost:8180/realms/garagem/protocol/openid-connect/token';
const ARQUIVOS = ['-f', 'docker-compose.yml', '-f', 'docker-compose.testes.yml'];
const executar = promisify(execFile);

export const FILTRO = { cidade: 'Belo Horizonte', precoMaximo: '70000.00', anoMinimo: 2021, cambio: 'AUTOMATICO' };
const registrados = JSON.parse(readFileSync(DOCUMENTOS, 'utf8'));

export const operacao = nome => readFileSync(path.join(OPERACOES, `${nome}.graphql`), 'utf8');
export const documento = nome => Object.keys(registrados)
  .find(id => new RegExp(`^(query|mutation|subscription) ${nome}\\b`).test(registrados[id]));

export async function entrar(usuario, cliente = 'garagem-app') {
  const resposta = await fetch(KEYCLOAK, { method: 'POST', body: new URLSearchParams(
    { grant_type: 'password', client_id: cliente, username: usuario, password: usuario }) });
  return (await resposta.json()).access_token;
}

/** Sends an operation with a trace of its own, so that the subgraph logs can be matched to it. */
export async function pedir(query, { url = DESENVOLVIMENTO, variables, documentId, token, cabecalhos } = {}) {
  const rastro = randomBytes(16).toString('hex');
  const resposta = await fetch(url, {
    method: 'POST',
    headers: {
      'content-type': 'application/json', accept: 'application/graphql-response+json',
      traceparent: `00-${rastro}-00f067aa0ba902b7-01`,
      ...(token ? { authorization: `Bearer ${token}` } : {}), ...cabecalhos,
    },
    body: JSON.stringify(documentId ? { documentId, variables } : { query, variables }),
  });
  return { status: resposta.status, cabecalhos: resposta.headers, rastro, ...(await resposta.json()) };
}

export const codigos = ({ errors = [] }) => errors.map(e => e.extensions?.code);

export async function compose(...argumentos) {
  const { stdout } = await executar('docker', ['compose', ...ARQUIVOS, ...argumentos],
    { cwd: RAIZ, maxBuffer: 64 * 1024 * 1024 });
  return stdout;
}

/** SQL queries by subgraph for one operation, from the logs: { anuncios: [2], vendedores: [1] } */
export async function consultasSql(rastro) {
  const linhas = (await compose('logs', '--since', '2m', '--no-color', 'anuncios', 'vendedores', 'interacoes'))
    .split('\n').filter(linha => linha.includes(rastro) && linha.includes('consultas SQL='));
  const porSubgrafo = {};
  for (const linha of linhas) {
    const subgrafo = linha.match(/^([a-z]+)-/)[1];
    (porSubgrafo[subgrafo] ??= []).push(Number(linha.match(/consultas SQL=(\d+)/)[1]));
  }
  return porSubgrafo;
}

export async function ate(condicao, prazoMs, oQue) {
  const fim = Date.now() + prazoMs;
  while (!(await condicao())) {
    if (Date.now() > fim) {
      throw new Error(`passou de ${prazoMs} ms: ${oQue}`);
    }
    await esperar(50);
  }
}

// a failed test must not leave the process waiting for its sockets
const sockets = [];
after(() => sockets.forEach(socket => socket.terminate()));

/** graphql-transport-ws client with only what the tests need. */
export async function conectar(token, url = DESENVOLVIMENTO) {
  const socket = new WebSocket(url.replace('http', 'ws'), 'graphql-transport-ws');
  sockets.push(socket);
  const recebidas = new Map();
  const encerramento = new Promise(resolve => socket.on('close', codigo => resolve(codigo)));
  let proxima = 0;
  await new Promise((resolve, reject) => {
    socket.on('error', reject);
    socket.on('open', () => socket.send(JSON.stringify({
      type: 'connection_init', payload: token ? { authorization: `Bearer ${token}` } : {} })));
    socket.on('message', dados => {
      const mensagem = JSON.parse(dados);
      if (mensagem.type === 'connection_ack') {
        resolve();
      } else if (mensagem.type === 'ping') {
        socket.send('{"type":"pong"}');
      } else {
        recebidas.get(mensagem.id)?.push(mensagem);
      }
    });
  });
  return {
    encerramento,
    assinar(query) {
      const id = String(++proxima);
      const mensagens = [];
      recebidas.set(id, mensagens);
      socket.send(JSON.stringify({ id, type: 'subscribe', payload: { query } }));
      return mensagens;
    },
    fechar: () => socket.close(),
  };
}

export const eventos = mensagens => mensagens.filter(m => m.type === 'next').map(m => m.payload.data);

/** The protocol does not confirm a subscription: gives it time to reach the subgraph. */
export const assinaturaChegar = () => esperar(1_500);
