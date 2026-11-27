/*
 * Raw response shapes from the Art Institute of Chicago API. Every field is
 * optional or nullable because the API omits fields freely; only lib/artic.ts
 * reads these types, and it narrows them into the domain.
 */

export interface MiniaturaApi {
  width?: number | null;
  height?: number | null;
  alt_text?: string | null;
  lqip?: string | null;
}

export interface ObraApi {
  id?: number;
  title?: string | null;
  artist_title?: string | null;
  artist_display?: string | null;
  date_display?: string | null;
  place_of_origin?: string | null;
  medium_display?: string | null;
  dimensions?: string | null;
  credit_line?: string | null;
  department_title?: string | null;
  classification_title?: string | null;
  style_title?: string | null;
  is_public_domain?: boolean | null;
  image_id?: string | null;
  thumbnail?: MiniaturaApi | null;
  term_titles?: string[] | null;
  description?: string | null;
}

export interface PaginacaoApi {
  total?: number;
  limit?: number;
  current_page?: number;
  total_pages?: number;
}

export interface RespostaBuscaApi {
  pagination?: PaginacaoApi;
  data?: ObraApi[];
}

export interface RespostaObraApi {
  data?: ObraApi;
}
