//! Dominant palette by k-means, twin of `app/src/operacoes/extrairPaleta.ts`.
//!
//! It does not transform the image: it extracts information from it. Every
//! iteration walks all pixels and measures each against every centroid, so
//! the work is pixels x colours x iterations.
//!
//! Deterministic on both sides: centroids start at evenly spaced pixels,
//! sums of integers in `f64` are exact, and ties go to the lowest index.

pub const CORES_MAXIMAS: usize = 16;
pub const ITERACOES_MAXIMAS: usize = 20;

/// Stops once no centroid moves by half a level or more on any channel.
const DESLOCAMENTO_MINIMO: f64 = 0.5;

type Rgb = [f64; 3];

/// Returns `[r, g, b, pixel count]` per colour, in centroid order.
pub fn extrair_paleta(pixels: &[u8], cores: usize) -> Vec<u32> {
    let (rgba, _) = pixels.as_chunks::<4>();
    if rgba.is_empty() {
        return Vec::new();
    }
    let cores = cores.clamp(1, CORES_MAXIMAS);
    let mut centroides = escolher_centroides_iniciais(rgba, cores);
    let mut contagens = vec![0u32; cores];

    for _ in 0..ITERACOES_MAXIMAS {
        let mut somas = vec![[0.0; 3]; cores];
        contagens.fill(0);
        for pixel in rgba {
            let cor = [
                f64::from(pixel[0]),
                f64::from(pixel[1]),
                f64::from(pixel[2]),
            ];
            let grupo = encontrar_mais_proximo(&centroides, &cor);
            somas[grupo][0] += cor[0];
            somas[grupo][1] += cor[1];
            somas[grupo][2] += cor[2];
            contagens[grupo] += 1;
        }
        let deslocamento = recalcular_centroides(&mut centroides, &somas, &contagens);
        if deslocamento < DESLOCAMENTO_MINIMO {
            break;
        }
    }

    centroides
        .iter()
        .zip(&contagens)
        .flat_map(|(centroide, &contagem)| {
            [
                centroide[0].round() as u32,
                centroide[1].round() as u32,
                centroide[2].round() as u32,
                contagem,
            ]
        })
        .collect()
}

/// Colour `c` starts at pixel `floor((2c + 1) * n / (2k))`: spread evenly.
fn escolher_centroides_iniciais(rgba: &[[u8; 4]], cores: usize) -> Vec<Rgb> {
    let total = rgba.len() as u64;
    (0..cores as u64)
        .map(|cor| {
            let indice = ((2 * cor + 1) * total / (2 * cores as u64)) as usize;
            let pixel = rgba[indice];
            [
                f64::from(pixel[0]),
                f64::from(pixel[1]),
                f64::from(pixel[2]),
            ]
        })
        .collect()
}

fn encontrar_mais_proximo(centroides: &[Rgb], cor: &Rgb) -> usize {
    let mut melhor = 0;
    let mut menor_distancia = f64::INFINITY;
    for (indice, centroide) in centroides.iter().enumerate() {
        let vermelho = cor[0] - centroide[0];
        let verde = cor[1] - centroide[1];
        let azul = cor[2] - centroide[2];
        let distancia = vermelho * vermelho + verde * verde + azul * azul;
        if distancia < menor_distancia {
            menor_distancia = distancia;
            melhor = indice;
        }
    }
    melhor
}

/// Moves each centroid to the mean of its pixels; an empty group keeps its
/// centroid. Returns the largest per-channel move.
fn recalcular_centroides(centroides: &mut [Rgb], somas: &[Rgb], contagens: &[u32]) -> f64 {
    let mut maior = 0.0_f64;
    for ((centroide, soma), &contagem) in centroides.iter_mut().zip(somas).zip(contagens) {
        if contagem == 0 {
            continue;
        }
        let quantidade = f64::from(contagem);
        for canal in 0..3 {
            let novo = soma[canal] / quantidade;
            maior = maior.max((novo - centroide[canal]).abs());
            centroide[canal] = novo;
        }
    }
    maior
}

#[cfg(test)]
mod testes {
    use super::*;

    #[test]
    fn separa_duas_cores_puras() {
        let mut pixels = [255u8, 0, 0, 255].repeat(30);
        pixels.extend([0u8, 0, 255, 255].repeat(10));
        let paleta = extrair_paleta(&pixels, 2);
        assert_eq!(paleta, vec![255, 0, 0, 30, 0, 0, 255, 10]);
    }

    #[test]
    fn imagem_vazia_nao_tem_paleta() {
        assert!(extrair_paleta(&[], 8).is_empty());
    }
}
