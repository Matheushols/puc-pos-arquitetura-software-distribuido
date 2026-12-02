/** Saves what the canvas shows as a PNG, entirely on the device. */
export async function salvarPng(canvas: HTMLCanvasElement, nome: string): Promise<void> {
  const blob = await new Promise<Blob | null>((resolver) => canvas.toBlob(resolver, 'image/png'));
  if (!blob) throw new Error('Não foi possível gerar o PNG.');
  const endereco = URL.createObjectURL(blob);
  const ancora = document.createElement('a');
  ancora.href = endereco;
  ancora.download = nome;
  ancora.click();
  // Revoking right away can cancel the download in some browsers.
  setTimeout(() => URL.revokeObjectURL(endereco), 1000);
}

/** "foto.jpg" becomes "foto-lente.png". */
export function nomearExportacao(original: string): string {
  const base = original.replace(/\.[^.]+$/, '') || 'imagem';
  return `${base}-lente.png`;
}
