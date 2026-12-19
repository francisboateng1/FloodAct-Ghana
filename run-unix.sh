#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
./mvnw clean test javafx:run
