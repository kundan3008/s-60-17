# MySQL with the BidVelocity init script baked in, so no bind mount is needed
# (works the same on a laptop, a VPS or a PaaS such as Coolify).
FROM mysql:8.0
COPY 01-databases.sh /docker-entrypoint-initdb.d/01-databases.sh
