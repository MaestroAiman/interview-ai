# Build : dépendances en cache, puis bundle Vite.
FROM node:22-alpine AS build
WORKDIR /app
COPY package.json package-lock.json ./
RUN npm ci --ignore-scripts
COPY . .
RUN npm run build \
    # Service worker de MSW : sert uniquement au mode « mock », jamais en production.
    && rm -f dist/mockServiceWorker.js

# Exécution : nginx non root sur 8080 (le port 8081 de l'hôte est mappé dans infra/docker-compose.yml).
FROM nginx:alpine
RUN rm /etc/nginx/conf.d/default.conf \
    && sed -i 's#^pid .*#pid /tmp/nginx.pid;#' /etc/nginx/nginx.conf \
    && chown -R nginx:nginx /var/cache/nginx /usr/share/nginx/html
COPY nginx.conf /etc/nginx/conf.d/web.conf
COPY --from=build --chown=nginx:nginx /app/dist /usr/share/nginx/html
USER nginx
EXPOSE 8080
HEALTHCHECK --interval=30s --timeout=3s CMD wget -qO- http://127.0.0.1:8080/ >/dev/null || exit 1
