# syntax=docker/dockerfile:1

# ---------- Étape 1 : compilation de l'application Angular ----------
FROM node:24-alpine AS build
WORKDIR /build
COPY package.json package-lock.json ./
RUN --mount=type=cache,target=/root/.npm npm ci
COPY . .
RUN npm run build

# ---------- Étape 2 : fichiers statiques servis par nginx ----------
FROM nginx:1.29-alpine
COPY nginx.conf /etc/nginx/conf.d/default.conf
COPY --from=build /build/dist/pharmap-web/browser /usr/share/nginx/html
RUN mkdir -p /var/log/pharmap
EXPOSE 80
