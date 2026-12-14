#!/bin/sh
set -eu

: "${API_BASE_URL:=}"
export API_BASE_URL
envsubst '${API_BASE_URL}' \
    < /etc/yanes/api-config.js.template \
    > /usr/share/nginx/html/api-config.js
