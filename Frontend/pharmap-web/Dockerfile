# syntax=docker/dockerfile:1

# ---------- Étape 1 : compiler l'application Angular ----------
FROM node:24-alpine AS build
WORKDIR /build
COPY package.json package-lock.json ./
RUN --mount=type=cache,target=/root/.npm npm ci
COPY . .
RUN npm run build

# ---------- Étape 2 : les fichiers compilés, servis par nginx ----------
FROM nginx:1.29-alpine
COPY nginx.conf /etc/nginx/conf.d/default.conf
COPY --from=build /build/dist/pharmap-web/browser /usr/share/nginx/html
EXPOSE 80
