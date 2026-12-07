# ---------- Stage 1: install libraries ----------
FROM node:22-alpine AS deps
WORKDIR /app
# Only the package files first, so libraries are re-downloaded only when they change
COPY package.json package-lock.json ./
RUN npm ci

# ---------- Stage 2: build the site ----------
FROM node:22-alpine AS build
WORKDIR /app
COPY --from=deps /app/node_modules ./node_modules
COPY . .
# The /api forwarding target is fixed at build time, so it's passed in here
ARG BACKEND_URL=http://app:8080
ENV BACKEND_URL=$BACKEND_URL
ENV NEXT_TELEMETRY_DISABLED=1
RUN npm run build

# ---------- Stage 3: the small image that actually runs ----------
FROM node:22-alpine AS run
WORKDIR /app
ENV NODE_ENV=production \
    NEXT_TELEMETRY_DISABLED=1 \
    PORT=3000 \
    HOSTNAME=0.0.0.0

# Never run the server as root inside the container
RUN addgroup -S app && adduser -S app -G app

COPY --from=build /app/public ./public
COPY --from=build --chown=app:app /app/.next/standalone ./
COPY --from=build --chown=app:app /app/.next/static ./.next/static

USER app
EXPOSE 3000
CMD ["node", "server.js"]