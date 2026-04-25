# Multi-stage build — Node 20 build → nginx:alpine serve
FROM node:20-alpine AS builder

WORKDIR /app

# Cache npm dependencies
COPY src/main/frontend/package*.json ./
RUN npm ci

# Build
COPY src/main/frontend/ ./
RUN npm run build

# Runtime image
FROM nginx:alpine

COPY --from=builder /app/dist /usr/share/nginx/html
COPY nginx-spa.conf /etc/nginx/conf.d/default.conf

EXPOSE 80

CMD ["nginx", "-g", "daemon off;"]
