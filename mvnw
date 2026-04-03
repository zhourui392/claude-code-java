#!/bin/sh
# Maven Wrapper script
# Adapted from https://github.com/apache/maven-wrapper

set -e

# Determine the project base directory
if [ -z "$MAVEN_PROJECTBASEDIR" ]; then
  MAVEN_PROJECTBASEDIR="$(cd "$(dirname "$0")" && pwd)"
  export MAVEN_PROJECTBASEDIR
fi

WRAPPER_PROPERTIES="$MAVEN_PROJECTBASEDIR/.mvn/wrapper/maven-wrapper.properties"
WRAPPER_JAR="$MAVEN_PROJECTBASEDIR/.mvn/wrapper/maven-wrapper.jar"

if [ -f "$WRAPPER_PROPERTIES" ]; then
  DIST_URL=$(grep 'distributionUrl' "$WRAPPER_PROPERTIES" | cut -d'=' -f2- | tr -d '\r')
  WRAPPER_URL=$(grep 'wrapperUrl' "$WRAPPER_PROPERTIES" | cut -d'=' -f2- | tr -d '\r')
fi

MAVEN_HOME="$HOME/.m2/wrapper/dists/apache-maven-3.9.9"

if [ ! -d "$MAVEN_HOME" ]; then
  echo "Downloading Maven..."
  mkdir -p "$MAVEN_HOME"
  TMP_FILE="$(mktemp)"
  if command -v curl > /dev/null 2>&1; then
    curl -fsSL "$DIST_URL" -o "$TMP_FILE"
  elif command -v wget > /dev/null 2>&1; then
    wget -q "$DIST_URL" -O "$TMP_FILE"
  else
    echo "Error: curl or wget required" >&2
    exit 1
  fi
  unzip -q "$TMP_FILE" -d "$MAVEN_HOME"
  rm -f "$TMP_FILE"
fi

MAVEN_BIN="$(find "$MAVEN_HOME" -name mvn -path '*/bin/mvn' | head -1)"

if [ -z "$MAVEN_BIN" ]; then
  echo "Error: Maven binary not found in $MAVEN_HOME" >&2
  exit 1
fi

exec "$MAVEN_BIN" "$@"
