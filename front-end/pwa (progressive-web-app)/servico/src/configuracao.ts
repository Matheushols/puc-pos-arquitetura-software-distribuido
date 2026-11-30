import { existsSync } from 'node:fs';

// .env is optional: in a container or CI the variables come from the
// environment itself.
if (existsSync('.env')) process.loadEnvFile('.env');

export interface Configuracao {
  porta: number;
  enderecoApp: string;
  chaveSecretaStripe: string | null;
  segredoWebhookStripe: string | null;
}

function lerOpcional(nome: string): string | null {
  const valor = process.env[nome]?.trim();
  return valor ? valor : null;
}

export function lerConfiguracao(): Configuracao {
  return {
    porta: Number(process.env.PORTA ?? 3001),
    enderecoApp: (lerOpcional('ENDERECO_APP') ?? 'http://localhost:4173').replace(/\/$/, ''),
    chaveSecretaStripe: lerOpcional('STRIPE_SECRET_KEY'),
    segredoWebhookStripe: lerOpcional('STRIPE_WEBHOOK_SECRET'),
  };
}
