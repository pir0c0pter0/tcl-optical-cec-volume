#!/bin/sh
# Baixa as bibliotecas usadas so para compilar (nao entram no repositorio).
set -e
cd "$(dirname "$0")"; mkdir -p lib
get() { [ -s "lib/$1" ] || curl -fL -o "lib/$1" "$2"; }
get android.jar https://repo1.maven.org/maven2/com/google/android/android/4.1.1.4/android-4.1.1.4.jar
get r8.jar https://dl.google.com/android/maven2/com/android/tools/r8/8.5.35/r8-8.5.35.jar
get apksig.jar https://dl.google.com/android/maven2/com/android/tools/build/apksig/8.5.0/apksig-8.5.0.jar
