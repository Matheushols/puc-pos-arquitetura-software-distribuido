//! Lente image filters, compiled to WebAssembly.
//!
//! Every operation has a twin in `app/src/operacoes` written in TypeScript
//! with the same algorithm, so measurements compare languages, not
//! algorithms.

use wasm_bindgen::prelude::*;

/// Module version, used by the app to confirm the module was instantiated.
#[wasm_bindgen]
pub fn versao() -> String {
    env!("CARGO_PKG_VERSION").to_string()
}
