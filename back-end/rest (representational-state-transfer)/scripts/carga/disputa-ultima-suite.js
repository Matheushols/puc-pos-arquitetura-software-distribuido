// Section 20.1, load level (k6, AGPL, free): 1,000 simultaneous bookings for the last unit (T05).
// It talks to the API on the internal network, as the gateway does, because through the gateway the plan limits
// would answer 429 long before the database is put to the test:
//
//   docker run --rm -i --network hospeda_interna -e NOITE=2027-06-14 grafana/k6:0.55.0 run - \
//     < scripts/carga/disputa-ultima-suite.js
//
// NOITE must be a night with both suites still free: the setup sells one of them, leaving one for the dispute.
import http from 'k6/http';
import { check } from 'k6';
import { uuidv4 } from 'https://jslib.k6.io/k6-utils/1.4.0/index.js';
import { Counter } from 'k6/metrics';

const API = __ENV.API || 'http://api:8080';
const NOITE = __ENV.NOITE || '2027-06-14';
const PARCEIROS = ['viaje-minas', 'reserva-ja', 'rota-turismo'];

const criadas = new Counter('reservas_criadas');
const recusadas = new Counter('reservas_sem_disponibilidade');

export const options = {
  scenarios: {
    disputa: { executor: 'per-vu-iterations', vus: 1000, iterations: 1, maxDuration: '2m' },
  },
  thresholds: {
    reservas_criadas: ['count==1'],
    reservas_sem_disponibilidade: ['count==999'],
  },
};

function saida(noite) {
  const d = new Date(noite + 'T12:00:00Z');
  d.setUTCDate(d.getUTCDate() + 1);
  return d.toISOString().substring(0, 10);
}

function reservar(parceiro) {
  const corpo = JSON.stringify({
    hotelId: 'pousada-serra-sao-jose', tipo: 'SUI', chegada: NOITE, saida: saida(NOITE), adultos: 2,
    hospede: { nome: 'Hóspede de carga', email: 'carga@exemplo.com' },
  });
  return http.post(`${API}/v1/reservas`, corpo, {
    headers: {
      'Content-Type': 'application/json',
      'X-Consumer-Username': parceiro,
      'Idempotency-Key': uuidv4(),
    },
  });
}

export function setup() {
  const resposta = reservar('viaje-minas');
  if (resposta.status !== 201) {
    throw new Error(`a noite ${NOITE} não tem as duas suítes livres (${resposta.status}); escolha outra NOITE`);
  }
}

export default function () {
  const resposta = reservar(PARCEIROS[__VU % PARCEIROS.length]);
  if (resposta.status === 201) criadas.add(1);
  if (resposta.status === 409) recusadas.add(1);
  check(resposta, { '201 ou 409': (r) => r.status === 201 || r.status === 409 });
}
