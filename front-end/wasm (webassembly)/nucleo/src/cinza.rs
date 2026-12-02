//! BT.601 luma in 8-bit fixed point, twin of `app/src/operacoes/cinza.ts`.
//!
//! The weights 77, 150 and 29 add up to 256, so the shift by 8 replaces a
//! division and 128 rounds to nearest. One multiply-add per channel: cheap
//! enough that copying pixels into the module costs more than the maths,
//! which is exactly what this operation is here to show.

/// Converts RGBA pixels to grey in place; alpha is left untouched.
pub fn converter_em_cinza(pixels: &mut [u8]) {
    let (rgba, _) = pixels.as_chunks_mut::<4>();
    for pixel in rgba {
        let [vermelho, verde, azul, _] = *pixel;
        let soma = 77 * u32::from(vermelho) + 150 * u32::from(verde) + 29 * u32::from(azul);
        // At most (256 * 255 + 128) >> 8 = 255, so the cast never truncates.
        let luma = ((soma + 128) >> 8) as u8;
        pixel[0] = luma;
        pixel[1] = luma;
        pixel[2] = luma;
    }
}

#[cfg(test)]
mod testes {
    use super::*;

    #[test]
    fn preserva_preto_branco_e_alfa() {
        let mut pixels = [0, 0, 0, 10, 255, 255, 255, 200];
        converter_em_cinza(&mut pixels);
        assert_eq!(pixels, [0, 0, 0, 10, 255, 255, 255, 200]);
    }

    #[test]
    fn pesa_verde_acima_de_vermelho_e_vermelho_acima_de_azul() {
        let mut pixels = [255, 0, 0, 255, 0, 255, 0, 255, 0, 0, 255, 255];
        converter_em_cinza(&mut pixels);
        assert_eq!([pixels[0], pixels[4], pixels[8]], [77, 149, 29]);
    }
}
