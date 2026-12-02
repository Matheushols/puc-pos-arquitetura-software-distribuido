import { describe, expect, it } from 'vitest';
import { converterEmCinza } from './cinza';

describe('converterEmCinza', () => {
  it('keeps black, white and alpha unchanged', () => {
    const pixels = new Uint8ClampedArray([0, 0, 0, 10, 255, 255, 255, 200]);
    converterEmCinza(pixels);
    expect([...pixels]).toEqual([0, 0, 0, 10, 255, 255, 255, 200]);
  });

  it('weights green above red and red above blue', () => {
    const pixels = new Uint8ClampedArray([255, 0, 0, 255, 0, 255, 0, 255, 0, 0, 255, 255]);
    converterEmCinza(pixels);
    expect([pixels[0], pixels[4], pixels[8]]).toEqual([77, 149, 29]);
  });
});
