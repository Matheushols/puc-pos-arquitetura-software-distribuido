//! Separable Gaussian blur, twin of `app/src/operacoes/desfocar.ts`.
//!
//! A horizontal pass writes into a temporary buffer and a vertical pass
//! writes back, so each pixel reads `2 * raio + 1` neighbours per pass.
//! Edges are handled by clamping coordinates. Alpha is left untouched.
//! Accumulation is in `f64` on both sides so the results match.

use std::collections::TryReserveError;

pub const RAIO_MAXIMO: u32 = 64;

/// Normalised weights for offsets `-raio..=raio`, with sigma = raio / 3.
pub fn montar_nucleo(raio: u32) -> Vec<f64> {
    let sigma = (f64::from(raio) / 3.0).max(0.5);
    let denominador = 2.0 * sigma * sigma;
    let raio = i64::from(raio);
    let pesos: Vec<f64> = (-raio..=raio)
        .map(|deslocamento| {
            let distancia = deslocamento as f64;
            (-(distancia * distancia) / denominador).exp()
        })
        .collect();
    let soma: f64 = pesos.iter().sum();
    pesos.into_iter().map(|peso| peso / soma).collect()
}

/// Blurs RGBA `pixels` in place. Allocates one temporary buffer per call,
/// outside the loops; fails instead of aborting if memory runs out.
pub fn desfocar(
    pixels: &mut [u8],
    largura: usize,
    altura: usize,
    raio: u32,
) -> Result<(), TryReserveError> {
    if raio == 0 || largura == 0 || altura == 0 {
        return Ok(());
    }
    let pesos = montar_nucleo(raio.min(RAIO_MAXIMO));
    let mut temporario = Vec::new();
    temporario.try_reserve_exact(pixels.len())?;
    temporario.resize(pixels.len(), 0);

    passar_na_horizontal(pixels, &mut temporario, largura, altura, &pesos);
    passar_na_vertical(&temporario, pixels, largura, altura, &pesos);
    Ok(())
}

/// Pixels viewed as RGBA quadruples: one bounds check per neighbour read
/// instead of one per channel. Same arithmetic, same order.
type Rgba = [u8; 4];

fn passar_na_horizontal(
    origem: &[u8],
    destino: &mut [u8],
    largura: usize,
    altura: usize,
    pesos: &[f64],
) {
    let (origem, _) = origem.as_chunks::<4>();
    let (destino, _) = destino.as_chunks_mut::<4>();
    let raio = (pesos.len() / 2) as isize;
    let ultima_coluna = largura as isize - 1;
    for y in 0..altura {
        let linha = &origem[y * largura..(y + 1) * largura];
        let saida = &mut destino[y * largura..(y + 1) * largura];
        for (x, pixel) in saida.iter_mut().enumerate() {
            let mut soma = [0.0; 3];
            for (indice, peso) in pesos.iter().enumerate() {
                let vizinho =
                    (x as isize + indice as isize - raio).clamp(0, ultima_coluna) as usize;
                acumular(&mut soma, *peso, &linha[vizinho]);
            }
            escrever_rgb(pixel, soma);
        }
    }
}

fn passar_na_vertical(
    origem: &[u8],
    destino: &mut [u8],
    largura: usize,
    altura: usize,
    pesos: &[f64],
) {
    let (origem, _) = origem.as_chunks::<4>();
    let (destino, _) = destino.as_chunks_mut::<4>();
    let raio = (pesos.len() / 2) as isize;
    let ultima_linha = altura as isize - 1;
    for y in 0..altura {
        let saida = &mut destino[y * largura..(y + 1) * largura];
        for (x, pixel) in saida.iter_mut().enumerate() {
            let mut soma = [0.0; 3];
            for (indice, peso) in pesos.iter().enumerate() {
                let vizinho = (y as isize + indice as isize - raio).clamp(0, ultima_linha) as usize;
                acumular(&mut soma, *peso, &origem[vizinho * largura + x]);
            }
            escrever_rgb(pixel, soma);
        }
    }
}

fn acumular(soma: &mut [f64; 3], peso: f64, pixel: &Rgba) {
    soma[0] += peso * f64::from(pixel[0]);
    soma[1] += peso * f64::from(pixel[1]);
    soma[2] += peso * f64::from(pixel[2]);
}

/// Rounds half away from zero, like `Math.round` for these non-negative
/// values; `as u8` saturates, like `Uint8ClampedArray`.
fn escrever_rgb(pixel: &mut Rgba, soma: [f64; 3]) {
    pixel[0] = soma[0].round() as u8;
    pixel[1] = soma[1].round() as u8;
    pixel[2] = soma[2].round() as u8;
}

#[cfg(test)]
mod testes {
    use super::*;

    #[test]
    fn pesos_somam_um_e_sao_simetricos() {
        let pesos = montar_nucleo(8);
        assert_eq!(pesos.len(), 17);
        assert!((pesos.iter().sum::<f64>() - 1.0).abs() < 1e-12);
        assert_eq!(pesos[0], pesos[16]);
    }

    #[test]
    fn imagem_uniforme_nao_muda() {
        let mut pixels = [120u8, 40, 200, 255].repeat(25);
        let original = pixels.clone();
        desfocar(&mut pixels, 5, 5, 3).unwrap_or_else(|_| unreachable!());
        assert_eq!(pixels, original);
    }

    #[test]
    fn espalha_um_ponto_claro() {
        let mut pixels = [0u8, 0, 0, 255].repeat(25);
        pixels[12 * 4] = 255;
        desfocar(&mut pixels, 5, 5, 2).unwrap_or_else(|_| unreachable!());
        assert!(pixels[12 * 4] < 255);
        assert!(pixels[11 * 4] > 0);
    }
}
