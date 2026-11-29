# Build context: the monorepo root, because the shell depends on pacotes/ and infra/.
FROM node:24-alpine AS construcao
WORKDIR /mirante
COPY pacotes ./pacotes
COPY apps/casca/package.json apps/casca/package-lock.json apps/casca/
RUN cd apps/casca && npm ci --no-audit --no-fund
COPY apps/casca apps/casca
RUN cd apps/casca && npm run build

FROM nginx:1.29-alpine
COPY infra/nginx.conf /etc/nginx/conf.d/default.conf
COPY --from=construcao /mirante/apps/casca/dist /usr/share/nginx/html
EXPOSE 4000
