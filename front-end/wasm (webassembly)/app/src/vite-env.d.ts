/// <reference types="vite/client" />

interface ImportMetaEnv {
  /** Measurement-only server for the third column; the editor never calls it. */
  readonly VITE_ENDERECO_SERVIDOR?: string;
}

interface ImportMeta {
  readonly env: ImportMetaEnv;
}
