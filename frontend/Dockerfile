# Image du front PoolUp, construite par docker compose.
# Contexte de build : la RACINE du dépôt (pas frontend/), pour que le build ait accès à
# openapi/openapi.json, d'où est généré le client TypeScript. Voir ../.dockerignore.

# Étape 1 : build Angular
FROM node:24-alpine AS build
WORKDIR /app

# Dépendances d'abord : cette couche reste en cache tant que package*.json ne change pas
COPY frontend/package.json frontend/package-lock.json frontend/
RUN cd frontend && npm ci

COPY openapi/ openapi/
COPY frontend/ frontend/
RUN cd frontend && npm run build

# Étape 2 : nginx sert les fichiers construits et relaie /api/, /ws et Swagger vers le back
FROM nginx:1.27-alpine
COPY frontend/nginx.conf /etc/nginx/conf.d/default.conf
COPY --from=build /app/frontend/dist/poolup/browser/ /usr/share/nginx/html/
EXPOSE 80
