#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
TOOLS="$ROOT/.tools"
mkdir -p "$TOOLS"
cd "$TOOLS"

JDK_URL="https://github.com/adoptium/temurin17-binaries/releases/download/jdk-17.0.20%2B8/OpenJDK17U-jdk_aarch64_mac_hotspot_17.0.20_8.tar.gz"
MAVEN_URL="https://archive.apache.org/dist/maven/maven-3/3.9.9/binaries/apache-maven-3.9.9-bin.tar.gz"

if [[ ! -x "$TOOLS/jdk-17/Contents/Home/bin/java" ]]; then
  echo "==> Temurin JDK 17 (macOS aarch64)"
  curl -fL "$JDK_URL" -o jdk17.tar.gz
  mkdir -p jdk-extract
  tar -xzf jdk17.tar.gz -C jdk-extract
  mv jdk-extract/jdk-17.0.20+8 jdk-17
  rm -rf jdk-extract jdk17.tar.gz
fi

if [[ ! -x "$TOOLS/apache-maven-3.9.9/bin/mvn" ]]; then
  echo "==> Apache Maven 3.9.9"
  curl -fsSL "$MAVEN_URL" -o maven.tar.gz
  tar -xzf maven.tar.gz
  rm maven.tar.gz
fi

# shellcheck disable=SC1091
. "$ROOT/scripts/env.sh"
java -version
mvn -version
echo "Bootstrap complete. Example: ./scripts/env.sh mvn spring-boot:run"
