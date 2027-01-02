FROM node:22-bookworm-slim

RUN apt-get update \
 && apt-get install -y --no-install-recommends git python3 python3-pip build-essential ca-certificates \
 && rm -rf /var/lib/apt/lists/* \
 

USER node
WORKDIR /workspace
ENV HOME=/home/node
