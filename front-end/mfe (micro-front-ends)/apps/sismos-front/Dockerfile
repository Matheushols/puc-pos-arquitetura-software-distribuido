# Build context: the monorepo root, because the slice depends on pacotes/.
FROM node:24-alpine AS construcao
WORKDIR /mirante
COPY pacotes ./pacotes
COPY apps/sismos-front/package.json apps/sismos-front/package-lock.json apps/sismos-front/
RUN cd apps/sismos-front && npm ci --no-audit --no-fund
COPY apps/sismos-front apps/sismos-front
RUN cd apps/sismos-front && npm run build

FROM nginx:1.29-alpine
ENV ENDERECO_DO_SERVICO=http://sismos-servico:4202
COPY apps/sismos-front/nginx.conf.template /etc/nginx/templates/default.conf.template
COPY --from=construcao /mirante/apps/sismos-front/dist /usr/share/nginx/html
EXPOSE 4102
