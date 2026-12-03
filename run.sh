#!/bin/sh
set -eu
cd "$(dirname "$0")"
: "${DB_USER:?Set DB_USER}"
: "${DB_PASSWORD:?Set DB_PASSWORD}"
mkdir -p build
javac -encoding UTF-8 -d build src/data/EquipmentService.java src/ui/MainApp.java
exec java -cp "build:lib/mysql-connector-j-26.10.0.jar" ui.MainApp
