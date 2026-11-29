FROM composer:2 AS dependencias
WORKDIR /app
COPY composer.json composer.lock ./
RUN composer install --no-dev --no-scripts --no-autoloader --prefer-dist --no-interaction

FROM php:8.4-cli-alpine
WORKDIR /app
COPY --from=dependencias /usr/bin/composer /usr/bin/composer
COPY --from=dependencias /app/vendor ./vendor
COPY . .
RUN composer dump-autoload --optimize --no-dev \
    && cp -n .env.example .env \
    && php artisan key:generate --force \
    && php artisan config:cache \
    && php artisan route:cache
EXPOSE 4201
# The built-in server is enough for a read-only proxy whose answers are cached.
CMD ["php", "-S", "0.0.0.0:4201", "-t", "public"]
