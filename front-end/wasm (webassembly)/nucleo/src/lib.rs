//! Lente image filters, compiled to WebAssembly.
//!
//! Every operation has a twin in `app/src/operacoes` written in TypeScript
//! with the same algorithm, so measurements compare languages, not
//! algorithms.
//!
//! # The boundary
//!
//! The module only sees its own linear memory, so pixels have to be placed
//! there. Instead of JavaScript handing over an array that wasm-bindgen
//! copies in and out on every call, the flow is inverted:
//!
//! 1. [`Imagem::new`] allocates the buffer inside linear memory.
//! 2. JavaScript reads [`Imagem::ponteiro`] and builds a typed-array view
//!    over that region.
//! 3. Pixels are written straight into the view: no extra copy.
//! 4. Operations receive only the handle, which knows the address and the
//!    dimensions.
//! 5. The result is read back from the same region.
//!
//! Pixels cross once per image, not once per operation.

mod cinza;
mod desfocar;
mod paleta;

use wasm_bindgen::prelude::*;

/// Module version, used by the app to confirm the module was instantiated.
#[wasm_bindgen]
pub fn versao() -> String {
    env!("CARGO_PKG_VERSION").to_string()
}

/// An RGBA image whose pixels live in the module's linear memory.
#[wasm_bindgen]
pub struct Imagem {
    pixels: Vec<u8>,
    largura: u32,
    altura: u32,
}

#[wasm_bindgen]
impl Imagem {
    /// Allocates a zeroed buffer for `largura` x `altura` RGBA pixels.
    ///
    /// Fails with a readable error instead of aborting when memory runs out:
    /// a panic would cross the boundary as an opaque trap.
    #[wasm_bindgen(constructor)]
    pub fn new(largura: u32, altura: u32) -> Result<Imagem, JsError> {
        let tamanho = calcular_tamanho(largura, altura)
            .ok_or_else(|| JsError::new("Dimensões de imagem grandes demais."))?;
        let mut pixels = Vec::new();
        pixels.try_reserve_exact(tamanho).map_err(|_| {
            JsError::new("Memória insuficiente no módulo WebAssembly para esta imagem.")
        })?;
        pixels.resize(tamanho, 0);
        Ok(Imagem {
            pixels,
            largura,
            altura,
        })
    }

    /// Address of the first pixel inside linear memory.
    ///
    /// Stays valid while the image lives, because the buffer is never
    /// resized; any view built on it still has to be rebuilt after memory
    /// grows, since growth detaches the underlying `ArrayBuffer`.
    pub fn ponteiro(&self) -> *const u8 {
        self.pixels.as_ptr()
    }

    /// Buffer length in bytes (4 per pixel).
    #[wasm_bindgen(getter)]
    pub fn tamanho(&self) -> usize {
        self.pixels.len()
    }

    #[wasm_bindgen(getter)]
    pub fn largura(&self) -> u32 {
        self.largura
    }

    #[wasm_bindgen(getter)]
    pub fn altura(&self) -> u32 {
        self.altura
    }

    #[wasm_bindgen(js_name = aplicarCinza)]
    pub fn aplicar_cinza(&mut self) {
        cinza::converter_em_cinza(&mut self.pixels);
    }

    /// Dominant colours by k-means, as `[r, g, b, pixel count]` per colour.
    /// Only these few numbers cross back; the pixels stay where they are.
    #[wasm_bindgen(js_name = extrairPaleta)]
    pub fn extrair_paleta(&self, cores: u32) -> Vec<u32> {
        paleta::extrair_paleta(&self.pixels, cores as usize)
    }

    /// Gaussian blur; may grow linear memory for its temporary buffer, so
    /// JavaScript views must be rebuilt afterwards.
    #[wasm_bindgen(js_name = aplicarDesfoque)]
    pub fn aplicar_desfoque(&mut self, raio: u32) -> Result<(), JsError> {
        desfocar::desfocar(
            &mut self.pixels,
            self.largura as usize,
            self.altura as usize,
            raio,
        )
        .map_err(|_| JsError::new("Memória insuficiente no módulo WebAssembly para o desfoque."))
    }
}

fn calcular_tamanho(largura: u32, altura: u32) -> Option<usize> {
    usize::try_from(largura)
        .ok()?
        .checked_mul(usize::try_from(altura).ok()?)?
        .checked_mul(4)
}

#[cfg(test)]
mod testes {
    use super::*;

    #[test]
    fn calcula_quatro_bytes_por_pixel() {
        assert_eq!(calcular_tamanho(3, 2), Some(24));
    }

    #[test]
    fn aloca_o_buffer_com_o_tamanho_da_imagem() {
        let imagem = Imagem::new(4, 3).unwrap_or_else(|_| unreachable!());
        assert_eq!(imagem.tamanho(), 48);
    }
}
