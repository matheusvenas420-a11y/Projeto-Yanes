FROM nginx:alpine
ENV NGINX_ENVSUBST_FILTER=^PORT$
COPY nginx/default.conf.template /etc/nginx/templates/default.conf.template
COPY api-config.js.template /etc/yanes/api-config.js.template
COPY docker-entrypoint/15-api-config.sh /docker-entrypoint.d/15-api-config.sh
COPY *.html *.css *.js *.ino /usr/share/nginx/html/
RUN chmod +x /docker-entrypoint.d/15-api-config.sh
EXPOSE 8080
