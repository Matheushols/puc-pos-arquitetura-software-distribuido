export default {
  "/api/clima": {
    target: process.env.ENDERECO_DO_SERVICO ?? "http://localhost:4203",
    changeOrigin: true,
  },
};
