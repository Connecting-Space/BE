#!/bin/sh
set -e

DB_HOST=${DB_HOST:-db}
DB_PORT=${DB_PORT:-3306}
MONGO_HOST=${MONGO_HOST:-mongo}
MONGO_PORT=${MONGO_PORT:-27017}

echo "Waiting for MySQL at $DB_HOST:$DB_PORT..."
while ! nc -z $DB_HOST $DB_PORT; do
  sleep 1
done

echo "Waiting for MongoDB at $MONGO_HOST:$MONGO_PORT..."
while ! nc -z $MONGO_HOST $MONGO_PORT; do
  sleep 1
done

echo "Starting application..."
exec java -jar /app/app.jar

