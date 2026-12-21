// Section 18.2: the opening of the registrations. An arrival rate, not a number of users: the load is the rate at
// which runners click, whatever the latency. 7% of the names have an apostrophe, the share that breaks 1.8.0.
import http from 'k6/http';
import { check } from 'k6';
import crypto from 'k6/crypto';
import exec from 'k6/execution';

const ENTRADA = __ENV.ENTRADA;
const TAXA = parseInt(__ENV.TAXA || '300');
const PICO = __ENV.PICO || '3m';
const SEGREDO_DO_WEBHOOK = __ENV.WEBHOOK_SEGREDO;

export const options = {
  scenarios: {
    abertura: {
      executor: 'ramping-arrival-rate',
      startRate: 0,
      timeUnit: '1s',
      preAllocatedVUs: Math.max(50, TAXA),
      maxVUs: parseInt(__ENV.USUARIOS || '25000'),
      stages: [
        { target: TAXA, duration: '20s' },
        { target: TAXA, duration: PICO },
        { target: 0, duration: '20s' },
      ],
    },
  },
  thresholds: {
    // The SLO of the opening (section 13.3): 99% of the requests below 1 s, under 1% of errors.
    'http_req_duration{name:inscricao}': ['p(99)<1000'],
    http_req_failed: ['rate<0.01'],
  },
};

export function setup() {
  let provaId = __ENV.PROVA_ID;
  const provas = http.get(`${ENTRADA}/api/provas`).json();
  const prova = provaId ? provas.find((p) => p.id === provaId) : provas.sort((a, b) => a.aberturaInscricoes < b.aberturaInscricoes ? 1 : -1)[0];
  if (!prova) {
    throw new Error('Nenhuma prova publicada: rode scripts/agendar-abertura.sh antes');
  }
  // Drawn once here: each VU runs the init code on its own, and a seed drawn there would differ per VU and repeat CPFs.
  const semente = parseInt(__ENV.SEMENTE || `${Date.now() % 100000000}`);
  return { provaId: prova.id, categorias: prova.categorias.map((c) => c.nome), semente };
}

const NOMES = ['Ana Souza', 'Bruno Lima', 'Carla Dias', 'Diego Alves', 'Elisa Rocha', 'Fabio Reis', 'Gabriela Melo',
  'Heitor Nunes', 'Isabela Costa', 'João Pereira', 'Larissa Gomes', 'Marcos Silva', 'Natália Araújo'];

export default function (dados) {
  const sequencia = dados.semente + exec.scenario.iterationInTest;
  const nome = sequencia % 100 < 7 ? `Conceição D'Ávila ${sequencia % 1000}` : NOMES[sequencia % NOMES.length];
  const resposta = http.post(`${ENTRADA}/api/inscricoes`, JSON.stringify({
    provaId: dados.provaId,
    cpf: cpf(sequencia),
    nome,
    categoria: dados.categorias[sequencia % dados.categorias.length],
    meio: sequencia % 10 < 7 ? 'PIX' : 'CARTAO',
  }), { headers: { 'Content-Type': 'application/json' }, tags: { name: 'inscricao' } });
  check(resposta, { 'reservada ou na espera': (r) => r.status === 201 || r.status === 200 });
  // Nine in ten pay the Pix at once; the others let the 15 minutes run out (RN01) and free the place for the list.
  if (resposta.status === 201 && resposta.json('meio') === 'PIX' && Math.floor(sequencia / 10) % 10 < 9) {
    pagarPix(resposta.json('id'));
  }
}

// The bank confirms the Pix to the gateway, and the gateway calls Pagamentos back, signed (section 8.4).
function pagarPix(inscricaoId) {
  const corpo = JSON.stringify({ idExterno: `cob-${inscricaoId}`, status: 'PAGA' });
  const aviso = http.post(`${ENTRADA}/api/pagamentos/webhooks`, corpo, {
    headers: { 'Content-Type': 'application/json', 'X-Assinatura': crypto.hmac('sha256', SEGREDO_DO_WEBHOOK, corpo, 'hex') },
    tags: { name: 'webhook' },
  });
  check(aviso, { 'pix confirmado': (r) => r.status === 204 });
}

// A valid CPF for each number, the same rule as the tests of Inscrições.
function cpf(sequencia) {
  const base = String(100000000 + (sequencia % 800000000)).padStart(9, '0').split('').map(Number);
  const digito = (d, n) => {
    let soma = 0;
    for (let i = 0; i < n; i++) soma += d[i] * (n + 1 - i);
    const resto = (soma * 10) % 11;
    return resto === 10 ? 0 : resto;
  };
  base.push(digito(base, 9));
  base.push(digito(base, 10));
  return base.join('');
}
