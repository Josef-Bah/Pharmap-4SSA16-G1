# Image Docker du front Pharmap (Angular servi par nginx)
# Construction : docker build -t pharmap-web .

# ---------- Etape 1 : compiler l'application Angular ----------
FROM node:24-alpine AS build
WORKDIR /build
COPY package.json package-lock.json ./
RUN npm ci --no-audit --no-fund
COPY . .
RUN npm run build

# ---------- Etape 2 : image finale, nginx et les fichiers compiles ----------
FROM nginx:1.28-alpine
RUN mkdir -p /var/log/pharmap
COPY nginx.conf /etc/nginx/conf.d/default.conf
COPY --from=build /build/dist/pharmap-web/browser /usr/share/nginx/html
EXPOSE 80
