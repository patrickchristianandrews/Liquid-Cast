FROM node:22-bookworm-slim AS node
FROM slskd/slskd:latest
COPY --from=node /usr/local/bin/node /usr/local/bin/node
WORKDIR /liquid
COPY server.mjs ./
COPY public ./public
RUN mkdir -p /data && chown -R 1000:1000 /data /liquid
USER 1000:1000
HEALTHCHECK NONE
EXPOSE 8080
ENTRYPOINT ["/usr/bin/tini","--"]
CMD ["/usr/local/bin/node","server.mjs"]