# nucleo

Módulo em Rust com os filtros pesados da Lente, compilado para WebAssembly.

## Requisitos

```bash
rustup target add wasm32-unknown-unknown
cargo install wasm-pack
```

## Compilar

```bash
wasm-pack build --target web --release
```

A saída vai para `pkg/`, que a aplicação consome como dependência local (`"nucleo": "file:../nucleo/pkg"`). Depois de recompilar o módulo, basta reiniciar o servidor do Vite.

`--target web` gera um módulo ES que se instancia com `init()`. É o formato que funciona dentro de um Web Worker sem plugin de empacotamento: o Vite reconhece o `new URL('nucleo_bg.wasm', import.meta.url)` gerado e emite o binário como arquivo próprio.

## Verificar

```bash
cargo fmt --check
cargo clippy --all-targets -- -D warnings
cargo test
```

O perfil de release usa `opt-level = 3`, `lto` e `codegen-units = 1`, e o `wasm-opt -O3` roda depois da compilação.
