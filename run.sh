#!/bin/sh
set -eu

cd -- "$(dirname -- "$0")"
exec ./mvnw -q compile exec:exec
