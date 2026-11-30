const NOMES_CATEGORIAS: Record<string, string> = {
  beauty: 'Beleza',
  fragrances: 'Fragrâncias',
  furniture: 'Móveis',
  groceries: 'Mercado',
  'home-decoration': 'Decoração',
  'kitchen-accessories': 'Cozinha',
  laptops: 'Notebooks',
  'mens-shirts': 'Camisas masculinas',
  'mens-shoes': 'Calçados masculinos',
  'mens-watches': 'Relógios masculinos',
  'mobile-accessories': 'Acessórios para celular',
  motorcycle: 'Motos',
  'skin-care': 'Cuidados com a pele',
  smartphones: 'Smartphones',
  'sports-accessories': 'Esportes',
  sunglasses: 'Óculos de sol',
  tablets: 'Tablets',
  tops: 'Blusas',
  vehicle: 'Veículos',
  'womens-bags': 'Bolsas',
  'womens-dresses': 'Vestidos',
  'womens-jewellery': 'Joias',
  'womens-shoes': 'Calçados femininos',
  'womens-watches': 'Relógios femininos',
};

const ENVIO_EXPRESSO = 'Entrega em 24 horas';

const PRAZOS_ENVIO: Record<string, string> = {
  'Ships overnight': ENVIO_EXPRESSO,
  'Ships in 1-2 business days': 'Entrega em 1 a 2 dias úteis',
  'Ships in 3-5 business days': 'Entrega em 3 a 5 dias úteis',
  'Ships in 1 week': 'Entrega em 1 semana',
  'Ships in 2 weeks': 'Entrega em 2 semanas',
  'Ships in 1 month': 'Entrega em 1 mês',
};

const UNIDADES_GARANTIA: Record<string, [singular: string, plural: string]> = {
  week: ['semana', 'semanas'],
  month: ['mês', 'meses'],
  months: ['mês', 'meses'],
  year: ['ano', 'anos'],
};

export function traduzirCategoria(slug: string): string {
  return NOMES_CATEGORIAS[slug] ?? slug;
}

export function traduzirEnvio(texto: string): string {
  return PRAZOS_ENVIO[texto] ?? texto;
}

export function traduzirGarantia(texto: string): string {
  if (texto === 'No warranty') return 'Sem garantia';
  if (texto === 'Lifetime warranty') return 'Garantia vitalícia';

  const partes = /^(\d+) (\w+) warranty$/.exec(texto);
  const unidade = partes ? UNIDADES_GARANTIA[partes[2] ?? ''] : undefined;
  if (!partes || !unidade) return texto;

  const quantidade = Number(partes[1]);
  return `Garantia de ${quantidade} ${quantidade === 1 ? unidade[0] : unidade[1]}`;
}

export function ehEntregaExpressa(envio: string): boolean {
  return envio === ENVIO_EXPRESSO;
}
