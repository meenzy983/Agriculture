FROM alpine:3.20
RUN apk add --no-cache \
    mysql-client \
    postgresql16-client \
    gzip \
    gnupg \
    bash \
    tzdata
RUN ln -sf /usr/share/zoneinfo/Asia/Shanghai /etc/localtime
COPY backup.sh /backup.sh
RUN chmod +x /backup.sh
COPY entrypoint.sh /entrypoint.sh
RUN chmod +x /entrypoint.sh
ENTRYPOINT ["/entrypoint.sh"]
