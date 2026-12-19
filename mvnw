#!/usr/bin/env bash
set -euo pipefail

PROJECT_ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
MAVEN_VERSION="3.10.3"
MAVEN_SHA512="008350813d96c3c8acfb9aab794f4ee6604d6834a48b313201a4dbd37836b65b1a116dd1f70a6352155fd9cde0296574beb00ee74e9d3484ecd233932d298fe9"
MAVEN_URL="https://dlcdn.apache.org/maven/maven-3/${MAVEN_VERSION}/binaries/apache-maven-${MAVEN_VERSION}-bin.zip"

if ! command -v java >/dev/null 2>&1; then
  echo "Java was not found. Install JDK 25 or later and set JAVA_HOME." >&2
  exit 1
fi

JAVA_MAJOR="$(java -XshowSettings:properties -version 2>&1 | awk -F'= ' '/java.specification.version/ {print $2; exit}' | tr -d '[:space:]')"
if [[ -z "${JAVA_MAJOR}" ]]; then
  echo "Could not determine the Java version. Check JAVA_HOME and PATH." >&2
  exit 1
fi
if [[ "${JAVA_MAJOR}" == "1." ]]; then JAVA_MAJOR="${JAVA_MAJOR#1.}"; fi
if ! [[ "${JAVA_MAJOR}" =~ ^[0-9]+$ ]] || (( JAVA_MAJOR < 25 )); then
  echo "FloodAct requires JDK 25 or later (detected Java ${JAVA_MAJOR})." >&2
  exit 1
fi

MAVEN_CACHE_ROOT="${MAVEN_USER_HOME:-${HOME}/.m2}/wrapper/dists"
MAVEN_HOME="${MAVEN_CACHE_ROOT}/apache-maven-${MAVEN_VERSION}"
MAVEN_BIN="${MAVEN_HOME}/bin/mvn"

if [[ ! -x "${MAVEN_BIN}" ]]; then
  for tool in curl unzip; do
    if ! command -v "${tool}" >/dev/null 2>&1; then
      echo "The first Maven setup requires '${tool}'. Install it and retry." >&2
      exit 1
    fi
  done
  mkdir -p "${MAVEN_CACHE_ROOT}"
  TEMP_DIR="$(mktemp -d "${MAVEN_CACHE_ROOT}/maven-${MAVEN_VERSION}.XXXXXX")"
  trap 'rm -rf "${TEMP_DIR}"' EXIT
  ARCHIVE="${TEMP_DIR}/apache-maven-${MAVEN_VERSION}-bin.zip"
  echo "Downloading Apache Maven ${MAVEN_VERSION}..."
  curl --fail --location --retry 3 --retry-delay 2 "${MAVEN_URL}" --output "${ARCHIVE}"

  if command -v sha512sum >/dev/null 2>&1; then
    printf '%s  %s\n' "${MAVEN_SHA512}" "${ARCHIVE}" | sha512sum --check --status
  elif command -v shasum >/dev/null 2>&1; then
    printf '%s  %s\n' "${MAVEN_SHA512}" "${ARCHIVE}" | shasum -a 512 --check --status
  else
    echo "A SHA-512 utility (sha512sum or shasum) is required to verify Maven." >&2
    exit 1
  fi
  echo "Maven archive checksum verified."
  unzip -q "${ARCHIVE}" -d "${TEMP_DIR}"
  EXTRACTED="${TEMP_DIR}/apache-maven-${MAVEN_VERSION}"
  if [[ ! -x "${EXTRACTED}/bin/mvn" ]]; then
    echo "The verified Maven archive did not contain the expected executable." >&2
    exit 1
  fi
  rm -rf "${MAVEN_HOME}"
  mv "${EXTRACTED}" "${MAVEN_HOME}"
fi

exec "${MAVEN_BIN}" -f "${PROJECT_ROOT}/pom.xml" "$@"
