FROM node:24-alpine@sha256:deb5d6677935319519001805859a80efb24b45a7e9e291f574809f3b938eba6f AS build
WORKDIR /build
COPY package.json package-lock.json ./
RUN --mount=type=cache,id=careeros-npm,target=/root/.npm npm ci --no-audit --no-fund
COPY index.html vite.config.js ./
COPY public ./public
COPY src ./src
RUN npm run build

FROM nginx:stable-alpine@sha256:83cc137be6094da4a311e2882a048eb15d463ff06250f4c05dd611d27468bdce
COPY nginx.conf /etc/nginx/nginx.conf
COPY --from=build /build/dist /usr/share/nginx/html
USER 101:101
EXPOSE 8080
HEALTHCHECK --interval=10s --timeout=5s --start-period=10s --retries=5 \
    CMD wget -q -T 4 -O /dev/null http://127.0.0.1:8080/index.html && wget -q -T 4 -O /dev/null http://127.0.0.1:8080/actuator/health || exit 1
ENTRYPOINT ["nginx","-g","daemon off;"]
