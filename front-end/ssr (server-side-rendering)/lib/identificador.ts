const PADRAO_ID = /^[1-9]\d{0,9}$/;

// The route segment is untrusted input: anything but a positive integer is a 404, never an API call.
export function lerIdObra(segmento: string): number | null {
  return PADRAO_ID.test(segmento) ? Number(segmento) : null;
}
