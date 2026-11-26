# syntax=docker/dockerfile:1
# Build the SPA with Node 20, serve it with an unprivileged nginx that also proxies the API, so
# the browser talks to one origin (cookies stay first-party; no CORS needed).
FROM node:20.20.2-alpine3.22 AS build
WORKDIR /app
COPY package.json package-lock.json ./
# --ignore-scripts: no git hooks or other install scripts inside the image.
RUN npm ci --ignore-scripts --no-audit --no-fund
COPY . .
RUN npm run build

FROM nginxinc/nginx-unprivileged:1.28.0-alpine3.21
COPY nginx.conf /etc/nginx/conf.d/default.conf
COPY --from=build /app/dist /usr/share/nginx/html
EXPOSE 8080
HEALTHCHECK --interval=10s --timeout=3s --retries=5 CMD wget -qO- http://127.0.0.1:8080/healthz || exit 1
