FROM pgvector/pgvector:0.8.2-pg18@sha256:42e7f6b4e1eceb02ff14e3e6bc6108bbe259abbe83879dc1845d0da1ddeb555d
RUN install -d -o postgres -g postgres -m 0750 /run/careeros-key
COPY --chmod=0555 start.sh /usr/local/bin/careeros-start
COPY --chmod=0555 init.sh /docker-entrypoint-initdb.d/10-careeros.sh
USER postgres
ENTRYPOINT ["careeros-start"]
CMD ["postgres"]
