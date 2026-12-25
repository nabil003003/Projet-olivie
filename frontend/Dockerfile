FROM node:20-alpine AS build
WORKDIR /app

ARG VITE_GATEWAY_URL=http://localhost:8080
ARG VITE_KEYCLOAK_TOKEN_URL=http://localhost:8180/realms/olv2/protocol/openid-connect/token
ENV VITE_GATEWAY_URL=$VITE_GATEWAY_URL
ENV VITE_KEYCLOAK_TOKEN_URL=$VITE_KEYCLOAK_TOKEN_URL

COPY package*.json ./
RUN npm ci --ignore-scripts

COPY . .
RUN npm run build

FROM nginxinc/nginx-unprivileged:1.27-alpine
COPY nginx.conf /etc/nginx/conf.d/default.conf
COPY --from=build /app/dist /usr/share/nginx/html
EXPOSE 8080
